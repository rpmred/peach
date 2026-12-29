// swift-tools-version: 5.10
import Foundation
import PackageDescription

let pkgDir = URL(fileURLWithPath: #filePath).deletingLastPathComponent()
#if arch(arm64)
let archDir = "macosArm64"
#else
let archDir = "macosX64"
#endif
let fwDir = ProcessInfo.processInfo.environment["PEACH_AGENT_FRAMEWORK_DIR"]
    ?? pkgDir.appendingPathComponent("../../peach-agent/build/bin/\(archDir)/debugFramework").standardizedFileURL.path

let fwSwift: [SwiftSetting] = [.unsafeFlags(["-F", fwDir])]
let fwLink: [LinkerSetting] = [.unsafeFlags(["-F", fwDir, "-framework", "PeachAgent", "-Xlinker", "-rpath", "-Xlinker", fwDir])]

let package = Package(
    name: "PeachDesktopMacOS",
    platforms: [.macOS(.v14)],
    products: [.library(name: "PeachBrowserCore", targets: ["PeachBrowserCore"])],
    targets: [
        .target(name: "PeachBrowserCore", resources: [.process("Resources")], swiftSettings: fwSwift, linkerSettings: fwLink),
        .testTarget(name: "PeachBrowserCoreTests", dependencies: ["PeachBrowserCore"], swiftSettings: fwSwift),
    ]
)
