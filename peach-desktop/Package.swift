// swift-tools-version: 5.10
import PackageDescription

let package = Package(
    name: "PeachDesktop",
    platforms: [.macOS(.v14)],
    products: [.library(name: "PeachDesktop", targets: ["PeachDesktop"])],
    targets: [
        .target(name: "PeachDesktop"),
        .testTarget(name: "PeachDesktopTests", dependencies: ["PeachDesktop"]),
    ]
)
