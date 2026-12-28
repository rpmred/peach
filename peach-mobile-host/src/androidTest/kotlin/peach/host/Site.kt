package peach.host

import java.net.ServerSocket
import java.net.Socket
import java.util.Collections
import kotlin.concurrent.thread

/** A small web site inside the test, on this phone only. It writes down every request that reaches it. */
class Site : AutoCloseable {
    private val door = ServerSocket(0, 50, java.net.InetAddress.getByName("127.0.0.1"))
    val address = "http://127.0.0.1:${door.localPort}"
    val seen: MutableList<String> = Collections.synchronizedList(mutableListOf())

    init {
        thread(isDaemon = true) {
            while (!door.isClosed) runCatching { door.accept() }.getOrNull()?.let { thread(isDaemon = true) { answer(it) } }
        }
    }

    private fun answer(line: Socket) = line.use {
        val first = it.getInputStream().bufferedReader().readLine() ?: return@use
        val (method, path) = first.split(" ")
        seen += "$method $path"
        val page = PAGES[path.substringBefore('?')]
        val body = (page ?: "<title>Nothing here</title><p>Nothing here.").toByteArray()
        it.getOutputStream().apply {
            write("HTTP/1.1 ${if (page == null) "404 Not Found" else "200 OK"}\r\nContent-Type: text/html; charset=utf-8\r\nContent-Length: ${body.size}\r\nConnection: close\r\n\r\n".toByteArray())
            write(body)
            flush()
        }
    }

    override fun close() = door.close()

    private companion object {
        const val HEAD = "<!doctype html><meta name=viewport content='width=device-width,initial-scale=1'><style>body{font:18px sans-serif}a,button,input,select{font:inherit;display:block;margin:14px 0;padding:10px}</style>"
        val PAGES = mapOf(
            "/" to "$HEAD<title>Parcel office</title><h1>Parcel office</h1><a href=/holiday>Opening hours</a><a href=/order>Order form</a><a href=/plans>Plans</a><a href=/long>Long page</a>",
            "/holiday" to "$HEAD<title>Opening hours</title><h1>Opening hours</h1><p>The parcel office is closed on 6 January.",
            "/plans" to "$HEAD<title>Plans</title><h1>Plans</h1><a href=/small>Small plan</a><a href=/large>Large plan</a>",
            "/small" to "$HEAD<title>Small plan</title><p>The small plan is 12 a month.",
            "/large" to "$HEAD<title>Large plan</title><p>The large plan is 9 a month.",
            "/long" to "$HEAD<title>Long page</title><h1>Long page</h1><div style='height:3000px'></div><p>The end of the page.",
            // It says in words what it noticed, so that the test can read what a real site could.
            "/order" to """$HEAD<title>Order form</title><h1>Order form</h1>
                <form action=/subscribe method=post><input name=who aria-label=Name placeholder=Name><input type=email aria-label=Email>
                <select aria-label=Size><option>Small<option>Medium<option>Large</select><button>Subscribe</button></form>
                <button type=button id=count>Count</button><p id=out>Nothing noticed.
                <script>
                const who = document.querySelector('[name=who]'), size = document.querySelector('select'), marks = [];
                let counted = 0;
                const tell = () => out.textContent = 'Name ' + who.value + '. Size ' + size.value + '. Counted ' + counted + '. ' + marks.join(' ');
                who.addEventListener('input', e => { marks.push('typed-' + e.isTrusted); tell(); });
                size.addEventListener('change', e => { marks.push('chosen-' + e.isTrusted); tell(); });
                count.addEventListener('click', e => { counted++; marks.push('pressed-' + e.isTrusted + '-' + e.pointerType + '-' + document.visibilityState); tell(); });
                if (globalThis.peachScript || globalThis.peachPage || globalThis.peachPort) marks.push('found-peach');
                </script>""",
        )
    }
}
