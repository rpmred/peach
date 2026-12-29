import Foundation
import XCTest

final class E2EServerHarness {
    let origin: String, secondaryOrigin: String, repoRoot: URL
    private let process: Process

    init() throws {
        self.repoRoot = URL(fileURLWithPath: #filePath)
            .deletingLastPathComponent().deletingLastPathComponent().deletingLastPathComponent().deletingLastPathComponent().deletingLastPathComponent()
        let venvPy = repoRoot.appendingPathComponent(".venv/bin/python").path
        let useVenv = FileManager.default.isExecutableFile(atPath: venvPy)
        let serverPy = repoRoot.appendingPathComponent("peach-code/e2e-sites/server.py").path
        let proc = Process()
        proc.executableURL = URL(fileURLWithPath: useVenv ? venvPy : "/usr/bin/env")
        proc.arguments = useVenv ? [serverPy, "--port", "0", "--secondary-port", "0"] : ["python3", serverPy, "--port", "0", "--secondary-port", "0"]
        let outPipe = Pipe()
        proc.standardOutput = outPipe; proc.standardError = FileHandle.nullDevice
        try proc.run(); self.process = proc

        var lineData = Data(); let fh = outPipe.fileHandleForReading
        while true { let c = fh.readData(ofLength: 1); if c.isEmpty || c.first == UInt8(ascii: "\n") { break }; lineData.append(c) }
        guard let obj = try JSONSerialization.jsonObject(with: lineData) as? [String: String],
              let o = obj["origin"], let sec = obj["secondary_origin"] else {
            proc.terminate(); throw NSError(domain: "E2EServerHarness", code: 1)
        }
        self.origin = o; self.secondaryOrigin = sec
    }

    deinit { if process.isRunning { process.terminate(); process.waitUntilExit() } }

    func reset() async throws {
        var req = URLRequest(url: URL(string: "\(origin)/__e2e/reset")!); req.httpMethod = "POST"
        let (_, resp) = try await URLSession.shared.data(for: req)
        XCTAssertEqual((resp as? HTTPURLResponse)?.statusCode, 200)
    }

    func state() async throws -> [String: Any] {
        let (data, _) = try await URLSession.shared.data(from: URL(string: "\(origin)/__e2e/state")!)
        return (try JSONSerialization.jsonObject(with: data) as? [String: Any]) ?? [:]
    }

    func validateMessagesAgainstSchema(_ jsonMessages: [String]) throws {
        let schemaPath = repoRoot.appendingPathComponent("peach-code/messages-v2.schema.json").path
        let venvPy = repoRoot.appendingPathComponent(".venv/bin/python").path
        let pyExec = FileManager.default.isExecutableFile(atPath: venvPy) ? venvPy : "/usr/bin/env"
        let py = "import json,sys;from jsonschema import Draft202012Validator;v=Draft202012Validator(json.load(open(sys.argv[1])));b=[(i,[e.message for e in v.iter_errors(m)]) for i,m in enumerate(json.load(sys.stdin))];b=[x for x in b if x[1]];sys.exit((print(json.dumps(b)) or 1) if b else 0)"
        let proc = Process()
        proc.executableURL = URL(fileURLWithPath: pyExec)
        proc.arguments = pyExec == venvPy ? ["-c", py, schemaPath] : ["python3", "-c", py, schemaPath]
        let inP = Pipe(), outP = Pipe(), errP = Pipe()
        proc.standardInput = inP; proc.standardOutput = outP; proc.standardError = errP
        try proc.run()
        inP.fileHandleForWriting.write("[\(jsonMessages.joined(separator: ","))]".data(using: .utf8)!)
        inP.fileHandleForWriting.closeFile(); proc.waitUntilExit()
        if proc.terminationStatus != 0 {
            let out = String(data: outP.fileHandleForReading.readDataToEndOfFile(), encoding: .utf8) ?? ""
            let err = String(data: errP.fileHandleForReading.readDataToEndOfFile(), encoding: .utf8) ?? ""
            XCTFail("messages-v2.schema.json validation failed: \(out) \(err)")
        }
    }
}
