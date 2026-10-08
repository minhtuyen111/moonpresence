cmake_minimum_required(VERSION 3.22)
project(moonpresence)

add_library(discord_partner_sdk SHARED IMPORTED)
set_target_properties(discord_partner_sdk PROPERTIES
    IMPORTED_LOCATION ${CMAKE_SOURCE_DIR}/libs/${ANDROID_ABI}/libdiscord_partner_sdk.so)

add_library(moonpresence SHARED native-lib.cpp)
target_include_directories(moonpresence PRIVATE ${CMAKE_SOURCE_DIR})
# Giấu symbol, xóa thông tin debug trong thư viện native
target_compile_options(moonpresence PRIVATE -O2 -fvisibility=hidden -fvisibility-inlines-hidden)
target_link_options(moonpresence PRIVATE -Wl,--strip-all -Wl,--exclude-libs,ALL)
target_link_libraries(moonpresence discord_partner_sdk log)
