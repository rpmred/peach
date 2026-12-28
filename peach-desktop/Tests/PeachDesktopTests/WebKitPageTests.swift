import Foundation
import Network
import XCTest
@testable import PeachDesktop

/// A few linked pages on this machine, and a record of every request that reached them.
final class Site: @unchecked Sendable {
    private let listener: NWListener
    private let lock = NSLock()
    private var requests: [String] = []
    private let pages: [String: String]
    private(set) var port: UInt16 = 0

    var seen: [String] {
        lock.lock()
        defer { lock.unlock() }
        return requests
    }

    init(pages: [String: String]) throws {
        self.pages = pages
        listener = try NWListener(using: .tcp, on: .any)
        let ready = DispatchSemaphore(value: 0)
        listener.stateUpdateHandler = { state in
            if case .ready = state { ready.signal() }
        }
        listener.newConnectionHandler = { [weak self] connection in
            connection.start(queue: .global())
            connection.receive(minimumIncompleteLength: 1, maximumLength: 65536) { data, _, _, _ in
                guard let self, let data, let first = String(decoding: data, as: UTF8.self).split(separator: "\r\n").first else {
                    return connection.cancel()
                }
                let parts = first.split(separator: " ")
                let path = parts.count > 1 ? String(parts[1]) : "/"
                self.lock.lock()
                self.requests.append("\(parts.first ?? "") \(path)")
                self.lock.unlock()
                let body = self.pages[path]
                let head = body == nil ? "HTTP/1.1 204 No Content\r\nContent-Length: 0\r\nConnection: close\r\n\r\n"
                    : "HTTP/1.1 200 OK\r\nContent-Type: text/html; charset=utf-8\r\nContent-Length: \(body!.utf8.count)\r\nConnection: close\r\n\r\n"
                connection.send(content: Data((head + (body ?? "")).utf8), completion: .contentProcessed { _ in connection.cancel() })
            }
        }
        listener.start(queue: .global())
        _ = ready.wait(timeout: .now() + 10)
        port = listener.port?.rawValue ?? 0
    }

    func url(_ path: String) -> URL { URL(string: "http://127.0.0.1:\(port)\(path)")! }
}

@MainActor
final class WebKitPageTests: XCTestCase {
    // What a page can tell: whether a click was real, and its own height at load and at each change.
    static let report = """
        <script>addEventListener('click', e => navigator.sendBeacon('/clicked?trusted=' + e.isTrusted + '&on=' + location.pathname), true);
        navigator.sendBeacon('/height?at=load&is=' + innerHeight + '&on=' + location.pathname);
        addEventListener('resize', () => navigator.sendBeacon('/height?at=resize&is=' + innerHeight + '&on=' + location.pathname));
        window.found = typeof collect + ' ' + typeof peachPage;</script>
        """

    func testThePageIsReadFromAWorldOfItsOwnAndALinkIsPressedWithRealInput() async throws {
        let site = try Site(pages: [
            "/": "<!doctype html><meta charset=utf-8><title>Parcel office</title><h1>Parcel office</h1>"
                + "<p>We keep your parcels safe.</p><a href='/hours'>Opening hours</a>" + Self.report,
            "/hours": "<!doctype html><meta charset=utf-8><title>Opening hours</title><h1>Opening hours</h1>"
                + "<p>Weekdays 9 to 5.</p>" + Self.report,
        ])
        let repository = URL(fileURLWithPath: #filePath).deletingLastPathComponent().deletingLastPathComponent()
            .deletingLastPathComponent().deletingLastPathComponent()
        let reader = try String(contentsOf: repository.appendingPathComponent("src/peach/extension/page.js"), encoding: .utf8)
        let page = WebKitPage(reader: reader)
        defer { page.close() }

        let refused = await page.open(site.url("/"))
        XCTAssertNil(refused)
        XCTAssertEqual(page.response, WebKitPage.Response(status: 200, challenge: false))

        // The same page.js that the Chrome host uses reads this page.
        let collected = try await page.run("collect", ["o-1"])
        let seen = try XCTUnwrap(collected as? [String: Any])
        XCTAssertEqual(seen["title"] as? String, "Parcel office")
        let elements = try XCTUnwrap(seen["elements"] as? [[String: Any]])
        let link = try XCTUnwrap(elements.first { $0["name"] as? String == "Opening hours" })
        XCTAssertEqual(link["role"] as? String, "link")
        XCTAssertEqual(link["submits"] as? String, "no")
        let text = try XCTUnwrap(seen["text"] as? [[String: Any]])
        XCTAssertTrue(text.contains { $0["text"] as? String == "We keep your parcels safe." })

        // The page's own scripts cannot see the reader or what it keeps.
        let found = try await page.view.evaluateJavaScript("window.found + ' ' + typeof collect + ' ' + typeof peachPage")
        XCTAssertEqual(found as? String, "undefined undefined undefined undefined")

        // A press at the place the reader names is real input to the page, and the link is followed.
        let ref = try XCTUnwrap(link["ref"] as? String)
        let located = try await page.run("locate", ["o-1", ref])
        let spot = try XCTUnwrap(located as? [String: Any])
        page.press(x: try XCTUnwrap(spot["x"] as? Double), y: try XCTUnwrap(spot["y"] as? Double))
        for _ in 0..<100 where !site.seen.contains("GET /hours") {
            try await Task.sleep(nanoseconds: 100_000_000)
        }
        try await Task.sleep(nanoseconds: 1_000_000_000)
        XCTAssertTrue(site.seen.contains("GET /hours"), "\(site.seen)")
        XCTAssertTrue(site.seen.contains("POST /clicked?trusted=true&on=/"), "\(site.seen)")
        XCTAssertTrue(page.earlier)

        // Rule 11: the page saw no change of its own height while it was read and pressed.
        XCTAssertFalse(site.seen.contains { $0.contains("at=resize") }, "\(site.seen)")
    }
}
