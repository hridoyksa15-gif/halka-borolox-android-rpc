cmake_minimum_required(VERSION 3.22.1)

project(halka_rpc)

set(CMAKE_CXX_STANDARD 20)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

add_library(
    halka_rpc
    SHARED
    halka_rpc.cpp
)

find_package(discord_partner_sdk REQUIRED CONFIG)

target_link_libraries(
    halka_rpc
    PRIVATE
    discord_partner_sdk::discord_partner_sdk
    android
    log
)
