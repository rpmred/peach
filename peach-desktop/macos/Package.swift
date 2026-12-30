// swift-tools-version: 5.10
import Foundation
import PackageDescription

let pkgDir = URL(fileURLWithPath: #filePath).deletingLastPathComponent()
let swiftExportPath = ProcessInfo.processInfo.environment["PEACH_AGENT_SWIFT_PACKAGE_DIR"]
    ?? pkgDir.appendingPathComponent("../../peach-agent/build/SwiftPackage/Debug").standardizedFileURL.path
let swiftExportPkgName = URL(fileURLWithPath: swiftExportPath).lastPathComponent

let package = Package(
    name: "PeachDesktopMacOS",
    platforms: [.macOS("15.0")],
    products: [
        .library(name: "PeachBrowserCore", targets: ["PeachBrowserCore"]),
        .library(name: "PeachBrowserUI", targets: ["PeachBrowserUI"]),
        .executable(name: "PeachBrowserApp", targets: ["PeachBrowserApp"]),
    ],
    dependencies: [
        .package(path: swiftExportPath),
    ],
    targets: [
        .target(
            name: "PeachBrowserCore",
            dependencies: [.product(name: "PeachAgentLibrary", package: swiftExportPkgName)],
            resources: [.process("Resources")]
        ),
        .target(
            name: "PeachBrowserUI",
            dependencies: ["PeachBrowserCore", .product(name: "PeachAgentLibrary", package: swiftExportPkgName)]
        ),
        .executableTarget(
            name: "PeachBrowserApp",
            dependencies: ["PeachBrowserUI", "PeachBrowserCore", .product(name: "PeachAgentLibrary", package: swiftExportPkgName)]
        ),
        .testTarget(
            name: "PeachBrowserCoreTests",
            dependencies: ["PeachBrowserCore", .product(name: "PeachAgentLibrary", package: swiftExportPkgName)]
        ),
        .testTarget(
            name: "PeachBrowserUITests",
            dependencies: ["PeachBrowserUI", "PeachBrowserCore", .product(name: "PeachAgentLibrary", package: swiftExportPkgName)]
        ),
    ]
)
