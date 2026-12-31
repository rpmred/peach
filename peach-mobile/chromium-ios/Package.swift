// swift-tools-version: 6.0
import PackageDescription

let package = Package(
    name: "PeachIOSBridge",
    platforms: [.iOS(.v18)],
    products: [
        .library(name: "PeachIOSBridge", targets: ["PeachIOSBridge"]),
    ],
    targets: [
        .target(name: "PeachIOSBridge"),
    ]
)
