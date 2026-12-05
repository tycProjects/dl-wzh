cmake_minimum_required(VERSION 3.22.1)
project("fortress")

add_library(native-lib SHARED native-lib.cpp)

target_compile_features(native-lib PRIVATE cxx_std_17)
target_compile_options(native-lib PRIVATE -Wall -Wextra)

find_library(log-lib log)
target_link_libraries(native-lib ${log-lib})
