# libintv.so -- jzIntv, its FujiNet cartridge and the desktop's session layer (all
# staged into ../cpp-generated/intv by tools/core/stage-core.sh), plus the Android
# files here that stand in for the desktop's SDL audio device, SDL gamepads and
# debugger, and draw the picture.

cmake_minimum_required(VERSION 3.22.1)
project(intv C CXX)

set(CMAKE_C_STANDARD 11)
set(CMAKE_C_STANDARD_REQUIRED ON)
set(CMAKE_CXX_STANDARD 20)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
set(CMAKE_POSITION_INDEPENDENT_CODE ON)

# AGP's debug build is -O0 unless told otherwise, and an unoptimised core
# makes every timing measured on it worthless. Before any target.
add_compile_options($<IF:$<CONFIG:Debug>,-O2,-O3>)
add_link_options(-Wl,-z,max-page-size=16384 -Wl,--gc-sections)
add_compile_options(-ffunction-sections -fdata-sections -fvisibility=hidden)

set(GEN "${CMAKE_CURRENT_SOURCE_DIR}/../cpp-generated/intv")
set(CORE "${GEN}/core")
if(NOT EXISTS "${GEN}/.source-info")
  message(FATAL_ERROR "${GEN} is not staged: run tools/core/stage-core.sh")
endif()
set_property(DIRECTORY APPEND PROPERTY CMAKE_CONFIGURE_DEPENDS "${GEN}/.source-info")

# ---- jzIntv: the desktop's list (core/CMakeLists.txt) ---------------------------
set(JZ
  svn_revision.c avi/avi.c event/event.c event/event_tbl.c mem/mem.c cfg/cfg.c cfg/usage.c
  cfg/mapping.c file/file.c file/elfi.c fujinet/fujibus.c fujinet/fn_sock.c fujinet/fujinet.c
  fujinet/fujinet_config_rom.c metadata/metadata.c metadata/cfgvar_metadata.c
  metadata/icarttag_metadata.c metadata/print_metadata.c gif/gif_enc.c gif/lzw_enc.c
  gfx/palette.c gfx/gfx.c speed/speed.c cp1600/cp1600.c cp1600/op_decode.c cp1600/op_exec.c
  cp1600/emu_link.c cp1600/op_exec_ext.c cp1600/req_q.c cp1600/tbl/fn_cond_br.c
  cp1600/tbl/fn_dir_2op.c cp1600/tbl/fn_imm_2op.c cp1600/tbl/fn_impl_1op_a.c
  cp1600/tbl/fn_impl_1op_b.c cp1600/tbl/fn_ind_2op.c cp1600/tbl/fn_reg_1op.c
  cp1600/tbl/fn_reg_2op.c cp1600/tbl/fn_rot_1op.c cp1600/tbl/formats.c jlp/jlp.c
  periph/periph.c minilzo/minilzo.c zlib/deflate.c zlib/adler32.c zlib/trees.c zlib/zutil.c
  name/name.c name/name_list.c misc/crc32.c misc/crc16.c misc/avl.c misc/ll.c
  misc/file_crc32.c misc/types.c misc/jzprint.c misc/printer.c lzoe/lzoe.c icart/icart.c
  icart/icartrom.c icart/icartbin.c icart/icartfile.c icart/icarttag.c
  icart/icarttag_authors.c icart/icarttag_printer.c ivoice/ivoice.c locutus/locutus.cpp
  locutus/luigi.cpp locutus/locutus_adapt.cpp locutus/locutus_types.cpp locutus/loc_to_bin.cpp
  locutus/bin_to_loc.cpp locutus/rom_to_loc.cpp emscripten/web_files.c serializer/serializer.c
  bincfg/bincfg.c bincfg/bincfg_grmr.tab.c bincfg/bincfg_lex.c bincfg/legacy.c ecs/ecs.c
  ay8910/ay8910.c demo/demo.c debug/debug.c debug/debug_dasm1600.c util/symtab.c
  debug/source.c stic/stic.c pads/pads.c pads/pads_cgc.c cheat/cheat.c scale/scale2x.c
  scale/scale3x.c plat/plat_lib.c plat/gnu_getopt.c plat/plat_gen.c mvi/mvi.c jzintv.c
  event/event_null.c joy/joy_null.c plat/plat_null.c plat/main_null.c)
list(TRANSFORM JZ PREPEND "${CORE}/jzintv-generated/src/")
add_library(jzintv OBJECT ${JZ})
# its zlib types ptrdiff_t itself, wrongly for 32-bit ARM, except on Termux
set_source_files_properties(
  "${CORE}/jzintv-generated/src/zlib/deflate.c" "${CORE}/jzintv-generated/src/zlib/adler32.c"
  "${CORE}/jzintv-generated/src/zlib/trees.c" "${CORE}/jzintv-generated/src/zlib/zutil.c"
  PROPERTIES COMPILE_DEFINITIONS __TERMUX__)
target_compile_definitions(jzintv PUBLIC
  JZINTV_VERSION_MAJOR=0x00 JZINTV_VERSION_MINOR=0x01 USE_AS_BACKEND USE_SYS_IOCTL)
# A cartridge it cannot use makes it exit(): only its thread may end (intv_host.c).
target_compile_definitions(jzintv PRIVATE $<$<COMPILE_LANGUAGE:C>:exit=intv_host_exit>)
target_include_directories(jzintv PUBLIC
  "${CORE}/jzintv-generated/src" "${CORE}/jzintv" "${CORE}/include")
target_include_directories(jzintv PRIVATE "${CORE}/src")
target_compile_options(jzintv PRIVATE -w)
set_target_properties(jzintv PROPERTIES CXX_STANDARD 14)

# ---- the host and the session, less audio_sdl.c, the debugger and the Help.
# gamepad_sdl.c is compiled over compat/SDL3/.
find_package(oboe REQUIRED CONFIG)
set(HOST "${CORE}/jzintv")
set(SESSION "${CORE}/src")
add_library(intv SHARED
  "${HOST}/desktop/gfx_desktop.c" "${HOST}/desktop/snd_desktop.c"
  "${HOST}/intv_audio.c" "${HOST}/intv_cartid.c" "${HOST}/intv_frame.c" "${HOST}/intv_host.c"
  "${SESSION}/bindings.c" "${SESSION}/controls.c" "${SESSION}/disc_geom.c"
  "${SESSION}/fujinet_runtime.c" "${SESSION}/gamepad_sdl.c" "${SESSION}/hid_keys.c"
  "${SESSION}/input.c" "${SESSION}/intv_keymap.c" "${SESSION}/media.c"
  "${SESSION}/overlay.c" "${SESSION}/pad_assign.c" "${SESSION}/paths.c" "${SESSION}/roms.c"
  "${SESSION}/session.c" "${SESSION}/settings.c" "${SESSION}/zipread.c"
  "${GEN}/generated/roms_embedded.c" "${GEN}/generated/overlays_embedded.c"
  android_pads.cpp audio_android.cpp debug_none.c display.cpp jni_bridge.cpp)
target_include_directories(intv PRIVATE
  "${CMAKE_CURRENT_SOURCE_DIR}" "${CMAKE_CURRENT_SOURCE_DIR}/audio"
  "${CMAKE_CURRENT_SOURCE_DIR}/compat" "${SESSION}")
target_link_libraries(intv PRIVATE
  jzintv oboe::oboe android log EGL GLESv3 z dl m)
