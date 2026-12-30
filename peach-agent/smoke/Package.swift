// swift-tools-version: 5.10
import Foundation
import PackageDescription

let pkgDir = URL(fileURLWithPath: #filePath).deletingLastPathComponent()
let swiftExportPath = ProcessInfo.processInfo.environment["PEACH_AGENT_SWIFT_PACKAGE_DIR"]
    ?? pkgDir.appendingPathComponent("../build/SwiftPackage/Debug").standardizedFileURL.path
let swiftExportPkgName = URL(fileURLWithPath: swiftExportPath).lastPathComponent

let package = Package(
    name: "PeachAgentSmoke",
    platforms: [.macOS("15.0")],
    dependencies: [
        .package(path: swiftExportPath),
    ],
    targets: [
        .executableTarget(
            name: "PeachAgentSmoke",
            dependencies: [.product(name: "PeachAgentLibrary", package: swiftExportPkgName)],
            path: ".",
            exclude: ["android"],
            sources: ["Consumer.swift"]
        ),
    ]
)
