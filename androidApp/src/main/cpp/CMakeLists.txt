cmake_minimum_required(VERSION 3.22.1)

project("mihomo_bridge")

add_library(
    mihomo_bridge
    SHARED
    mihomo_bridge.cpp
)

find_library(
    log-lib
    log
)

target_link_libraries(
    mihomo_bridge
    ${log-lib}
)