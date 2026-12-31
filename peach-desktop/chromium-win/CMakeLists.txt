cmake_minimum_required(VERSION 3.30)
project(peach_win_bridge LANGUAGES CXX)

set(CMAKE_CXX_STANDARD 20)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

add_library(peach_win_bridge INTERFACE)
target_include_directories(peach_win_bridge INTERFACE "${CMAKE_CURRENT_SOURCE_DIR}/src")
