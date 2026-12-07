cmake_minimum_required(VERSION 3.18.1)
project(mymusiclame C)

# LAME 3.100 MP3 encoder (LGPL), used to save converted songs as MP3
file(GLOB LAME_SRC ${CMAKE_CURRENT_SOURCE_DIR}/lame/*.c)
add_library(mymusiclame SHARED mp3encoder.c ${LAME_SRC})
target_include_directories(mymusiclame PRIVATE ${CMAKE_CURRENT_SOURCE_DIR}/lame)
target_compile_definitions(mymusiclame PRIVATE STDC_HEADERS HAVE_STDINT_H)
target_compile_options(mymusiclame PRIVATE -O2 -w)
target_link_options(mymusiclame PRIVATE "-Wl,-z,max-page-size=16384")
target_link_libraries(mymusiclame log m)
