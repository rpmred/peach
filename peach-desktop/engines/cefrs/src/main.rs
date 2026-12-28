//! What every engine of the test bed is asked to do, asked of Chromium Embedded (CEF) through
//! the Rust binding tauri-apps/cef-rs. See ../README.md. The test is the one in
//! ../electron/test.js: the same two pages, the same assertions, the same report line.
//!
//! Everything is called from inside this program. No debugging port is open: the DevTools
//! commands go through CefBrowserHost::SendDevToolsMessage, which has no socket behind it.
//!
//! CEF runs its own loop on the main thread. The test runs on a second thread and hands each
//! browser call to the main thread as a task, because CEF only takes them there.

#[cfg(target_os = "macos")]
fn main() {
    // A Mac needs an app bundle with five helper apps around the program. Not built here.
    eprintln!("FAILED this engine is not set up for macOS: it needs an app bundle");
    std::process::exit(2);
}

#[cfg(not(target_os = "macos"))]
fn main() {
    engine::main();
}

#[cfg(not(target_os = "macos"))]
mod engine {
    use cef::{args::Args, *};
    use serde_json::{json, Value};
    use std::cell::RefCell;
    use std::collections::VecDeque;
    use std::io::{BufRead, BufReader, Read, Write};
    use std::net::{TcpListener, TcpStream};
    use std::sync::atomic::{AtomicI32, Ordering};
    use std::sync::mpsc::{channel, Receiver, Sender};
    use std::sync::{Arc, Mutex, OnceLock};
    use std::thread;
    use std::time::{Duration, Instant};

    // What a page can tell: whether a click was real, and its own height at load and at each change.
    const REPORT: &str = "<script>addEventListener('click', e => navigator.sendBeacon('/clicked?trusted=' + e.isTrusted + '&on=' + location.pathname), true);\n\
navigator.sendBeacon('/height?at=load&is=' + innerHeight + '&on=' + location.pathname);\n\
addEventListener('resize', () => navigator.sendBeacon('/height?at=resize&is=' + innerHeight + '&on=' + location.pathname));\n\
window.found = typeof collect + ' ' + typeof peachPage;</script>";
    const HOME: &str = "<!doctype html><meta charset=utf-8><title>Parcel office</title><h1>Parcel office</h1>\
<p>We keep your parcels safe.</p><a href='/hours'>Opening hours</a>";
    const HOURS: &str = "<!doctype html><meta charset=utf-8><title>Opening hours</title><h1>Opening hours</h1>\
<p>Weekdays 9 to 5.</p>";

    /// The whole test may take this long. After it the step it stopped at is printed.
    const LIMIT: Duration = Duration::from_secs(150);

    /// What the main thread tells the test thread.
    enum Event {
        Created,
        Loaded { url: String, status: i32 },
        LoadFailed(String),
        Answer { id: i32, success: bool, body: String },
    }

    /// The browser's objects. Only the main thread touches them.
    #[derive(Clone, Default)]
    struct Ui {
        browser: Option<Browser>,
        view: Option<BrowserView>,
        window: Option<Window>,
        observing: Option<Registration>,
    }

    thread_local! {
        static UI: RefCell<Ui> = RefCell::new(Ui::default());
    }
    static EVENTS: OnceLock<Sender<Event>> = OnceLock::new();
    static STEP: Mutex<String> = Mutex::new(String::new());
    static SEEN: Mutex<Vec<String>> = Mutex::new(Vec::new());
    static EXIT: AtomicI32 = AtomicI32::new(-1);

    fn tell(event: Event) {
        if let Some(events) = EVENTS.get() {
            let _ = events.send(event);
        }
    }

    fn step(name: &str) {
        println!("STEP {name}");
        *STEP.lock().unwrap() = name.to_string();
    }

    fn seen() -> Vec<String> {
        SEEN.lock().unwrap().clone()
    }

    fn alloy() -> bool {
        std::env::var("PEACH_CEF_STYLE").as_deref() != Ok("chrome")
    }

    fn by_method() -> bool {
        std::env::var("PEACH_DEVTOOLS").as_deref() == Ok("method")
    }

    fn style() -> RuntimeStyle {
        // Alloy is the bare engine. Chrome style is the whole Chrome window, with bars of its own.
        if alloy() { RuntimeStyle::ALLOY } else { RuntimeStyle::CHROME }
    }

    // ---- The site: two pages, and a note of every request.

    fn answer(mut stream: TcpStream) {
        let mut reader = BufReader::new(match stream.try_clone() {
            Ok(copy) => copy,
            Err(_) => return,
        });
        let mut first = String::new();
        if reader.read_line(&mut first).unwrap_or(0) == 0 {
            return;
        }
        let mut length = 0usize;
        loop {
            let mut line = String::new();
            if reader.read_line(&mut line).unwrap_or(0) == 0 || line.trim().is_empty() {
                break;
            }
            if let Some((name, value)) = line.split_once(':') {
                if name.eq_ignore_ascii_case("content-length") {
                    length = value.trim().parse().unwrap_or(0);
                }
            }
        }
        let mut body = vec![0u8; length];
        let _ = reader.read_exact(&mut body);
        let mut parts = first.split_whitespace();
        let (method, path) = (parts.next().unwrap_or(""), parts.next().unwrap_or(""));
        SEEN.lock().unwrap().push(format!("{method} {path}"));
        let page = match path {
            "/" => Some(HOME),
            "/hours" => Some(HOURS),
            _ => None,
        };
        let reply = match page {
            Some(page) => {
                let html = format!("{page}{REPORT}");
                format!(
                    "HTTP/1.1 200 OK\r\nContent-Type: text/html; charset=utf-8\r\nContent-Length: {}\r\nConnection: close\r\n\r\n{html}",
                    html.len()
                )
            }
            None => "HTTP/1.1 204 No Content\r\nConnection: close\r\n\r\n".to_string(),
        };
        let _ = stream.write_all(reply.as_bytes());
    }

    // ---- CEF's callbacks. All of them arrive on the main thread.

    wrap_task! {
        struct Job {
            work: Arc<Mutex<Option<Box<dyn FnOnce() + Send>>>>,
        }

        impl Task {
            fn execute(&self) {
                let work = self.work.lock().unwrap().take();
                if let Some(work) = work {
                    work();
                }
            }
        }
    }

    wrap_dev_tools_message_observer! {
        struct Answers;

        impl DevToolsMessageObserver {
            fn on_dev_tools_method_result(
                &self,
                _browser: Option<&mut Browser>,
                message_id: ::std::os::raw::c_int,
                success: ::std::os::raw::c_int,
                result: Option<&[u8]>,
            ) {
                tell(Event::Answer {
                    id: message_id,
                    success: success != 0,
                    body: String::from_utf8_lossy(result.unwrap_or_default()).into_owned(),
                });
            }
        }
    }

    wrap_life_span_handler! {
        struct Life;

        impl LifeSpanHandler {
            fn on_after_created(&self, browser: Option<&mut Browser>) {
                let browser = browser.cloned().expect("no browser");
                let mut answers = Answers::new();
                let observing = browser
                    .host()
                    .and_then(|host| host.add_dev_tools_message_observer(Some(&mut answers)));
                UI.with(|ui| {
                    let mut ui = ui.borrow_mut();
                    ui.browser = Some(browser);
                    ui.observing = observing;
                });
                tell(Event::Created);
            }

            fn on_before_close(&self, _browser: Option<&mut Browser>) {
                UI.with(|ui| *ui.borrow_mut() = Ui::default());
                quit_message_loop();
            }
        }
    }

    wrap_load_handler! {
        struct Loads;

        impl LoadHandler {
            fn on_load_end(
                &self,
                _browser: Option<&mut Browser>,
                frame: Option<&mut Frame>,
                http_status_code: ::std::os::raw::c_int,
            ) {
                let Some(frame) = frame else { return };
                if frame.is_main() != 0 {
                    let url = CefString::from(&frame.url()).to_string();
                    tell(Event::Loaded { url, status: http_status_code });
                }
            }

            fn on_load_error(
                &self,
                _browser: Option<&mut Browser>,
                frame: Option<&mut Frame>,
                _error_code: Errorcode,
                error_text: Option<&CefString>,
                failed_url: Option<&CefString>,
            ) {
                if frame.is_some_and(|frame| frame.is_main() != 0) {
                    tell(Event::LoadFailed(format!(
                        "{} {}",
                        error_text.map(CefString::to_string).unwrap_or_default(),
                        failed_url.map(CefString::to_string).unwrap_or_default()
                    )));
                }
            }
        }
    }

    wrap_client! {
        struct Handlers;

        impl Client {
            fn life_span_handler(&self) -> Option<LifeSpanHandler> {
                Some(Life::new())
            }

            fn load_handler(&self) -> Option<LoadHandler> {
                Some(Loads::new())
            }
        }
    }

    wrap_browser_view_delegate! {
        struct ViewRules {
            style: RuntimeStyle,
        }

        impl ViewDelegate {}

        impl BrowserViewDelegate {
            fn browser_runtime_style(&self) -> RuntimeStyle {
                self.style
            }
        }
    }

    wrap_window_delegate! {
        struct WindowRules {
            view: RefCell<Option<BrowserView>>,
        }

        impl ViewDelegate {
            fn preferred_size(&self, _view: Option<&mut View>) -> Size {
                Size { width: 1280, height: 800 }
            }
        }

        impl PanelDelegate {}

        impl WindowDelegate {
            fn on_window_created(&self, window: Option<&mut Window>) {
                let view = self.view.borrow().clone();
                let (Some(window), Some(view)) = (window, view) else { return };
                window.add_child_view(Some(&mut View::from(&view)));
                window.show();
                UI.with(|ui| {
                    let mut ui = ui.borrow_mut();
                    ui.window = Some(window.clone());
                    ui.view = Some(view);
                });
            }

            fn on_window_destroyed(&self, _window: Option<&mut Window>) {
                *self.view.borrow_mut() = None;
            }

            fn can_close(&self, _window: Option<&mut Window>) -> ::std::os::raw::c_int {
                1
            }

            fn window_runtime_style(&self) -> RuntimeStyle {
                style()
            }
        }
    }

    wrap_browser_process_handler! {
        struct Starts;

        impl BrowserProcessHandler {
            fn on_context_initialized(&self) {
                // A real window with the page in it, made the way cef-rs's cefsimple makes one.
                // It opens on an empty page, so it is laid out and has the keyboard before any
                // page is in it.
                let mut client = Handlers::new();
                let mut rules = ViewRules::new(style());
                let view = browser_view_create(
                    Some(&mut client),
                    Some(&CefString::from("about:blank")),
                    Some(&BrowserSettings::default()),
                    None,
                    None,
                    Some(&mut rules),
                );
                let mut rules = WindowRules::new(RefCell::new(view));
                window_create_top_level(Some(&mut rules));
            }
        }
    }

    wrap_app! {
        struct Program;

        impl App {
            fn browser_process_handler(&self) -> Option<BrowserProcessHandler> {
                Some(Starts::new())
            }
        }
    }

    // ---- The test thread's side.

    /// Run something on CEF's main thread with the browser's objects, and wait for what it returns.
    fn on_ui<T: Send + 'static>(work: impl FnOnce(&Ui) -> T + Send + 'static) -> Result<T, String> {
        let (done, wait) = channel();
        let work: Box<dyn FnOnce() + Send> = Box::new(move || {
            // A copy, so a callback that arrives during the call can still write to UI.
            let ui = UI.with(|ui| ui.borrow().clone());
            let _ = done.send(work(&ui));
        });
        let mut job = Job::new(Arc::new(Mutex::new(Some(work))));
        if post_task(ThreadId::UI, Some(&mut job)) == 0 {
            return Err("CEF did not take a task for its main thread".into());
        }
        wait.recv_timeout(Duration::from_secs(30))
            .map_err(|_| "CEF's main thread did not run a task in 30 seconds".to_string())
    }

    struct Page {
        events: Receiver<Event>,
        kept: VecDeque<Event>,
        next: i32,
    }

    impl Page {
        /// The next event that `wanted` accepts. Others are kept for whoever asks for them.
        fn wait<T>(&mut self, seconds: u64, what: &str, mut wanted: impl FnMut(&Event) -> Option<T>) -> Result<T, String> {
            for at in 0..self.kept.len() {
                if let Some(found) = wanted(&self.kept[at]) {
                    self.kept.remove(at);
                    return Ok(found);
                }
            }
            let until = Instant::now() + Duration::from_secs(seconds);
            loop {
                let left = until.saturating_duration_since(Instant::now());
                let event = self.events.recv_timeout(left).map_err(|_| format!("No {what} in {seconds} seconds"))?;
                if let Event::LoadFailed(why) = &event {
                    return Err(format!("The page did not load: {why}"));
                }
                match wanted(&event) {
                    Some(found) => return Ok(found),
                    None => self.kept.push_back(event),
                }
            }
        }

        fn loaded(&mut self, address: &str) -> Result<i32, String> {
            let address = address.to_string();
            self.wait(60, &format!("load of {address}"), |event| match event {
                Event::Loaded { url, status } if url.starts_with(&address) => Some(*status),
                _ => None,
            })
        }

        /// One DevTools command, sent from inside the program, and its answer.
        fn command(&mut self, method: &str, parameters: Value) -> Result<Value, String> {
            self.next += 1;
            let id = self.next;
            let message = json!({"id": id, "method": method, "params": parameters}).to_string();
            let (name, parameters) = (method.to_string(), parameters.to_string());
            let sent = on_ui(move |ui| {
                let Some(host) = ui.browser.as_ref().and_then(|browser| browser.host()) else { return 0 };
                if by_method() {
                    // CEF's other way in, which takes the parameters as a dictionary. The Java
                    // binding uses this one.
                    let mut parameters = parse_json(Some(&CefString::from(parameters.as_str())), JsonParserOptions::RFC)
                        .and_then(|value| value.dictionary());
                    host.execute_dev_tools_method(id, Some(&CefString::from(name.as_str())), parameters.as_mut())
                } else {
                    host.send_dev_tools_message(Some(message.as_bytes()))
                }
            })?;
            if sent == 0 {
                return Err(format!("CEF did not take the DevTools command {method}"));
            }
            let (success, body) = self.wait(30, &format!("answer to {method}"), |event| match event {
                Event::Answer { id: answered, success, body } if *answered == id => Some((*success, body.clone())),
                _ => None,
            })?;
            if !success {
                return Err(format!("{method} failed: {body}"));
            }
            serde_json::from_str(&body).map_err(|error| format!("{method} answered {body}: {error}"))
        }

        /// Evaluate in a world of the page, or in the page's own world when none is given.
        fn evaluate(&mut self, expression: &str, world: Option<i64>) -> Result<Value, String> {
            let mut parameters = json!({"expression": expression, "returnByValue": true});
            if let Some(world) = world {
                parameters["contextId"] = json!(world);
            }
            let answer = self.command("Runtime.evaluate", parameters)?;
            if let Some(thrown) = answer.get("exceptionDetails") {
                return Err(format!("The page script failed: {thrown}"));
            }
            Ok(answer["result"]["value"].clone())
        }

        /// A fresh world in the page that the page's own scripts cannot see into, holding the reader.
        fn world(&mut self, reader: &str) -> Result<i64, String> {
            let tree = self.command("Page.getFrameTree", json!({}))?;
            let frame = tree["frameTree"]["frame"]["id"].as_str().ok_or(format!("No frame in {tree}"))?.to_string();
            let made = self.command("Page.createIsolatedWorld", json!({"frameId": frame, "worldName": "peach"}))?;
            let world = made["executionContextId"].as_i64().ok_or(format!("No world in {made}"))?;
            self.evaluate(&format!("{reader}\ntrue"), Some(world))?;
            Ok(world)
        }
    }

    fn want(holds: bool, evidence: impl FnOnce() -> String) -> Result<(), String> {
        if holds { Ok(()) } else { Err(evidence()) }
    }

    fn check(events: Receiver<Event>) -> Result<(), String> {
        let mut page = Page { events, kept: VecDeque::new(), next: 0 };
        let pause = |milliseconds| thread::sleep(Duration::from_millis(milliseconds));

        step("serve the two pages");
        let listener = TcpListener::bind("127.0.0.1:0").map_err(|error| error.to_string())?;
        let address = format!("http://127.0.0.1:{}", listener.local_addr().map_err(|error| error.to_string())?.port());
        thread::spawn(move || {
            for stream in listener.incoming().flatten() {
                thread::spawn(move || answer(stream));
            }
        });
        let reader = std::fs::read_to_string(concat!(env!("CARGO_MANIFEST_DIR"), "/../../../src/peach/extension/page.js"))
            .map_err(|error| format!("page.js: {error}"))?
            .replace("export function", "function");

        step("wait for the browser and its empty first page");
        page.wait(90, "browser", |event| matches!(event, Event::Created).then_some(()))?;
        page.loaded("about:blank")?;

        step("give the window the keyboard");
        on_ui(|ui| {
            if let Some(window) = &ui.window {
                window.show();
                window.activate();
            }
            if let Some(view) = &ui.view {
                view.request_focus();
            }
            if let Some(host) = ui.browser.as_ref().and_then(|browser| browser.host()) {
                host.set_focus(1);
            }
        })?;
        pause(1000);

        step("open the page");
        let home = format!("{address}/");
        let to = home.clone();
        on_ui(move |ui| {
            if let Some(frame) = ui.browser.as_ref().and_then(|browser| browser.main_frame()) {
                frame.load_url(Some(&CefString::from(to.as_str())));
            }
        })?;
        let status = page.loaded(&home)?;
        want(status == 200, || format!("The site answered {status}, not 200"))?;

        step("make the reader's world (first DevTools command)");
        let world = page.world(&reader)?;

        // Chromium drops a press, and says nothing, until the page's first paint. See ../README.md.
        step("wait for the first paint");
        let mut painted = false;
        for _ in 0..100 {
            painted = page.evaluate("performance.getEntriesByType('paint').length > 0", Some(world))? == json!(true);
            if painted {
                break;
            }
            pause(50);
        }
        want(painted, || "The page loaded but did not paint in time".into())?;

        // The same page.js that the Chrome host uses reads this page.
        step("read the page with page.js");
        let read = page.evaluate("collect(\"o-1\")", Some(world))?;
        want(read["title"] == "Parcel office", || format!("title: {}", read["title"]))?;
        let none = Vec::new();
        let links: Vec<&Value> = read["elements"].as_array().unwrap_or(&none).iter()
            .filter(|element| element["name"] == "Opening hours").collect();
        want(links.len() == 1, || format!("links: {}", read["elements"]))?;
        want(links[0]["role"] == "link", || format!("role: {}", links[0]))?;
        want(links[0]["submits"] == "no", || format!("submits: {}", links[0]))?;
        want(
            read["text"].as_array().unwrap_or(&none).iter().any(|block| block["text"] == "We keep your parcels safe."),
            || format!("text: {}", read["text"]),
        )?;

        // The page's own scripts cannot see the reader or what it keeps.
        step("look for the reader from the page's own world");
        let found = page.evaluate("window.found + ' ' + typeof collect + ' ' + typeof peachPage", None)?;
        want(found == "undefined undefined undefined undefined", || format!("The page can see the reader: {found}"))?;

        // A press at the place the reader names is real input to the page, and the link is followed.
        step("ask the reader where the link is");
        let spot = page.evaluate(&format!("locate(\"o-1\", {})", links[0]["ref"]), Some(world))?;
        let (x, y) = (spot["x"].as_f64().unwrap_or(-1.0).round(), spot["y"].as_f64().unwrap_or(-1.0).round());
        want(x >= 0.0 && y >= 0.0, || format!("No place for the link: {spot}"))?;

        let by = std::env::var("PEACH_PRESS").unwrap_or_else(|_| "host".into());
        step(&format!("press at {x},{y} through {by}"));
        if by == "devtools" {
            // Chromium's own input command, sent in-process like the others.
            for (kind, pressed) in [("mouseMoved", false), ("mousePressed", true), ("mouseReleased", true)] {
                let mut parameters = json!({"type": kind, "x": x, "y": y});
                if pressed {
                    parameters["button"] = json!("left");
                    parameters["clickCount"] = json!(1);
                }
                page.command("Input.dispatchMouseEvent", parameters)?;
            }
        } else {
            // CEF's own input calls on the browser host.
            on_ui(move |ui| {
                let Some(host) = ui.browser.as_ref().and_then(|browser| browser.host()) else { return };
                let at = MouseEvent { x: x as i32, y: y as i32, modifiers: 0 };
                host.send_mouse_move_event(Some(&at), 0);
                host.send_mouse_click_event(Some(&at), MouseButtonType::LEFT, 0, 1);
                host.send_mouse_click_event(Some(&at), MouseButtonType::LEFT, 1, 1);
            })?;
        }

        step("wait for the link to be followed");
        for _ in 0..100 {
            if seen().iter().any(|line| line == "GET /hours") {
                break;
            }
            pause(100);
        }
        pause(1000);
        let (active, focused) = on_ui(|ui| {
            (
                ui.window.as_ref().map(|window| window.is_active() != 0),
                ui.view.as_ref().map(|view| view.has_focus() != 0),
            )
        })?;
        let state = json!({
            "spot": spot, "windowActive": active, "viewFocused": focused,
            "pageFocused": page.evaluate("document.hasFocus()", None)?,
            "under": page.evaluate(&format!("document.elementFromPoint({x}, {y})?.tagName ?? \"nothing\""), None)?
        });
        let all = seen().join(" | ");
        want(seen().iter().any(|line| line == "GET /hours"), || format!("The link was not followed. {all} {state}"))?;
        want(seen().iter().any(|line| line == "POST /clicked?trusted=true&on=/"), || format!("No trusted click. {all}"))?;

        // Rule 11: the page saw no change of its own height while it was read and pressed.
        want(!seen().iter().any(|line| line.contains("at=resize")), || format!("The page saw a resize. {all}"))?;

        // No debugging port: none was asked for in the settings or on the command line.
        step("look for a debugging port");
        let port = on_ui(|_| {
            command_line_get_global()
                .map(|line| line.has_switch(Some(&CefString::from("remote-debugging-port"))) != 0
                    || line.has_switch(Some(&CefString::from("remote-debugging-pipe"))) != 0)
        })?;
        want(port == Some(false), || format!("A debugging port or pipe was asked for: {port:?}"))?;

        // Not pass or fail: what this engine tells a page about itself, for the test bed's record.
        step("report");
        let heights: Vec<String> = seen().into_iter().filter(|line| line.contains("/height?")).collect();
        println!("ENGINE REPORT {}", json!({
            "engine": "cefrs",
            "userAgent": page.evaluate("navigator.userAgent", None)?,
            "webdriver": page.evaluate("String(navigator.webdriver)", None)?,
            "heights": heights.join(" ")
        }));
        println!(
            "STATE {state} style={} press={by} devtools={}",
            if alloy() { "alloy" } else { "chrome" },
            if by_method() { "ExecuteDevToolsMethod" } else { "SendDevToolsMessage" }
        );
        Ok(())
    }

    pub fn main() {
        let args = Args::new();
        // Tell CEF which version of its API this program was built for. cefsimple does the same.
        let _ = api_hash(sys::CEF_API_VERSION_LAST, 0);

        // CEF starts this same program again for its renderer, GPU and other processes, with
        // --type=... on the command line. Those copies do their work inside execute_process.
        let code = execute_process(Some(args.as_main_args()), None::<&mut App>, std::ptr::null_mut());
        if code >= 0 {
            std::process::exit(code);
        }

        let (events, received) = channel();
        let _ = EVENTS.set(events);
        step("start CEF");

        // A hang ends here, with the step it stopped at.
        thread::spawn(|| {
            let started = Instant::now();
            while started.elapsed() < LIMIT {
                thread::sleep(Duration::from_millis(200));
                let code = EXIT.load(Ordering::SeqCst);
                if code >= 0 {
                    // The verdict is printed. Give CEF a little time to close, then leave anyway.
                    thread::sleep(Duration::from_secs(15));
                    println!("STEP CEF did not shut down in 15 seconds; leaving with the verdict already printed");
                    std::process::exit(code);
                }
            }
            println!(
                "FAILED no verdict after {} seconds. Stopped at STEP {}. Requests: {}",
                LIMIT.as_secs(),
                STEP.lock().unwrap(),
                seen().join(" | ")
            );
            std::process::exit(1);
        });

        thread::spawn(move || {
            let code = match check(received) {
                Ok(()) => {
                    println!("PASSED");
                    0
                }
                Err(evidence) => {
                    println!("FAILED at STEP {}: {evidence}", STEP.lock().unwrap());
                    1
                }
            };
            EXIT.store(code, Ordering::SeqCst);
            let closing = on_ui(|ui| {
                if let Some(host) = ui.browser.as_ref().and_then(|browser| browser.host()) {
                    host.close_browser(1);
                }
            });
            if closing.is_err() {
                std::process::exit(code);
            }
        });

        let cache = std::env::temp_dir().join(format!("peach-cefrs-{}", std::process::id()));
        let settings = Settings {
            // GitHub's Linux machines do not allow Chromium's sandbox, and on Windows CEF's
            // sandbox needs its own bootstrap.exe as the program. Off on both, for now.
            no_sandbox: 1,
            root_cache_path: CefString::from(cache.to_string_lossy().as_ref()),
            // 0 is "no debugging port".
            remote_debugging_port: 0,
            ..Default::default()
        };
        let mut program = Program::new();
        if initialize(Some(args.as_main_args()), Some(&settings), Some(&mut program), std::ptr::null_mut()) != 1 {
            println!("FAILED at STEP start CEF: cef_initialize refused");
            std::process::exit(1);
        }
        run_message_loop();
        shutdown();
        let _ = std::fs::remove_dir_all(cache);
        std::process::exit(if EXIT.load(Ordering::SeqCst) == 0 { 0 } else { 1 });
    }
}
