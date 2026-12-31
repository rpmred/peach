// swift-tools-version: 6.0
import PackageDescription

let package = Package(
    name: "PeachMacBridge",
    platforms: [.macOS(.v15)],
    products: [
        .library(name: "PeachMacBridge", targets: ["PeachMacBridge"]),
    ],
    targets: [
        .target(name: "PeachMacBridge"),
    ]
)
