cmake_minimum_required(VERSION 3.22)

set(CMAKE_C_COMPILER "/data/data/com.termux/files/usr/bin/clang" CACHE FILEPATH "" FORCE)
set(CMAKE_CXX_COMPILER "/data/data/com.termux/files/usr/bin/clang++" CACHE FILEPATH "" FORCE)

project(moonpresence)

add_library(discord_partner_sdk SHARED IMPORTED)

set_target_properties(discord_partner_sdk PROPERTIES
    IMPORTED_LOCATION
    ${CMAKE_SOURCE_DIR}/libs/${ANDROID_ABI}/libdiscord_partner_sdk.so
)

add_library(moonpresence SHARED native-lib.cpp)

target_include_directories(moonpresence PRIVATE
    ${CMAKE_SOURCE_DIR}
)

target_link_libraries(
    moonpresence
    discord_partner_sdk
    log
)
