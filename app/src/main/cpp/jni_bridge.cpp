/*
 * jni_bridge -- online.fujinet.go.intv.core.Native, over intvsession.h
 * and display.h. No behaviour lives here beyond marshalling and one lock.
 *
 * The lock: starting and stopping the machine takes it alone; a call that
 * needs the machine takes it shared and gives up when it cannot have it at
 * once, so the UI thread never waits for a start.
 *
 * Copyright (C) 2026 Thomas Cherryhomes
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
#include <android/log.h>
#include <android/native_window_jni.h>
#include <jni.h>
#include <sys/system_properties.h>

#include <atomic>
#include <cmath>
#include <cstdio>
#include <cstdlib>
#include <mutex>
#include <shared_mutex>
#include <string>
#include <vector>

extern "C" {
#include "intvsession.h"
extern int fujinet_patience_us;            // jzIntv's fujinet.c
}
#include "android_pads.h"
#include "audio_android.h"
#include "display.h"

#define FN(ret, name) \
  extern "C" JNIEXPORT ret JNICALL Java_online_fujinet_go_intv_core_Native_##name

namespace {

intvsession* g = nullptr;             // made once, never freed
std::shared_timed_mutex g_machine;

struct Machine {                       // the machine is there and stays there
  std::shared_lock<std::shared_timed_mutex> lock{g_machine, std::try_to_lock};
  explicit operator bool() const { return g && lock.owns_lock() && intvsession_is_running(g); }
};

std::string Str(JNIEnv* env, jstring s) {
  if (!s) return "";
  const char* c = env->GetStringUTFChars(s, nullptr);
  std::string r(c ? c : "");
  if (c) env->ReleaseStringUTFChars(s, c);
  return r;
}

// Not NewStringUTF: it aborts on bytes that are not UTF-8, and a log or a file
// name can hold any.
jstring JStr(JNIEnv* env, const std::string& s) {
  std::u16string out;
  out.reserve(s.size());
  for (size_t i = 0; i < s.size();) {
    const auto c = static_cast<unsigned char>(s[i]);
    const int n = c < 0x80 ? 1 : (c >> 5) == 6 ? 2 : (c >> 4) == 14 ? 3 : (c >> 3) == 30 ? 4 : 0;
    uint32_t cp = n == 1 ? c : n ? c & (0x7F >> n) : 0;
    bool ok = n && i + n <= s.size();
    for (int k = 1; ok && k < n; ++k) {
      const auto d = static_cast<unsigned char>(s[i + k]);
      ok = (d & 0xC0) == 0x80;
      cp = cp << 6 | (d & 0x3F);
    }
    if (!ok || cp > 0x10FFFF) { out.push_back(0xFFFD); ++i; continue; }
    if (cp >= 0x10000) {
      out.push_back(static_cast<char16_t>(0xD800 + ((cp - 0x10000) >> 10)));
      out.push_back(static_cast<char16_t>(0xDC00 + ((cp - 0x10000) & 0x3FF)));
    } else out.push_back(static_cast<char16_t>(cp));
    i += n;
  }
  return env->NewString(reinterpret_cast<const jchar*>(out.data()), static_cast<jsize>(out.size()));
}
jstring JStr(JNIEnv* env, const char* s) { return s ? JStr(env, std::string(s)) : nullptr; }

jboolean B(bool v) { return v ? JNI_TRUE : JNI_FALSE; }

}  // namespace

/* ---- lifecycle (on the session's worker thread) ----------------------------- */

FN(jboolean, create)(JNIEnv* env, jobject, jstring config_dir, jstring data_dir) {
  if (g) return JNI_TRUE;
  const std::string config = Str(env, config_dir), data = Str(env, data_dir);
  intvsession_paths paths{};
  paths.config_dir = config.c_str();
  paths.data_dir = data.c_str();
  g = intvsession_new(&paths);
  if (g) {
    display::SetOptions(intvsession_get_int(g, "smooth", 0));
    AudioSetVolume(intvsession_get_int(g, "volume", 100));
    display::Start(g);
  }
  return B(g);
}

namespace {
bool Start() {
  // for measuring: adb shell setprop debug.intv.patience 0, then start the app
  char us[PROP_VALUE_MAX] = "";
  if (__system_property_get("debug.intv.patience", us) > 0) fujinet_patience_us = std::atoi(us);
  display::MachineStarting();
  if (intvsession_start(g, nullptr) == 0) return true;
  display::MachineStopped();
  intvsession_stop(g);
  return false;
}
void Stop() {
  intvsession_stop(g);
  display::MachineStopped();
}
}  // namespace

FN(jboolean, start)(JNIEnv*, jobject) {
  const std::unique_lock lock(g_machine);
  return B(g && (intvsession_is_running(g) || Start()));
}
/* What the settings say now: a power cycle, and a new start for FujiNet. */
FN(jboolean, restart)(JNIEnv*, jobject) {
  const std::unique_lock lock(g_machine);
  if (!g) return JNI_FALSE;
  Stop();
  return B(Start());
}
/* A cartridge file into the slot, and the console off and on; "" is CONFIG.
 * FujiNet stays on. After one that jzIntv cannot run the console is off. */
FN(jboolean, insert)(JNIEnv* env, jobject, jstring path) {
  const std::string file = Str(env, path);
  const std::unique_lock lock(g_machine);
  if (!g) return JNI_FALSE;
  display::MachineStarting();
  if (intvsession_load_cart(g, file.c_str()) == 0) return JNI_TRUE;
  display::MachineStopped();
  return JNI_FALSE;
}
FN(void, stop)(JNIEnv*, jobject) {
  const std::unique_lock lock(g_machine);
  if (!g) return;
  Stop();
  intvsession_settings_flush(g);
}

FN(jboolean, isRunning)(JNIEnv*, jobject) { return B(g && intvsession_is_running(g)); }
FN(jstring, lastError)(JNIEnv* env, jobject) { return JStr(env, g ? intvsession_last_error(g) : "no session"); }

/* The console's RESET, for a moment. */
FN(void, reset)(JNIEnv*, jobject) { if (const Machine m; m) intvsession_reset_game(g); }

/* Onto FujiNet's SD card; "+" and where, or "-" and why not. */
FN(jstring, importToSd)(JNIEnv* env, jobject, jstring path) {
  char dest[1024] = "";
  if (!g) return JStr(env, "-no session");
  if (intvsession_import_cart_to_sd(g, Str(env, path).c_str(), dest, sizeof dest) == 0) return JStr(env, "+" + std::string(dest));
  return JStr(env, "-" + std::string(intvsession_last_error(g)));
}

/* ---- the console's ROMs, which the user has ---------------------------------------- */

FN(jint, romCount)(JNIEnv*, jobject) { return intvsession_rom_item_count(); }
FN(jstring, romTitle)(JNIEnv* env, jobject, jint i) {
  const intv_rom_item* r = intvsession_rom_item(i);
  return JStr(env, r ? r->name : nullptr);
}
FN(jboolean, romAvailable)(JNIEnv*, jobject, jint i) { return B(g && intvsession_rom_item_available(g, i)); }
FN(jboolean, hasSystemRoms)(JNIEnv*, jobject) { return B(g && intvsession_has_system_roms(g)); }
FN(jboolean, hasEcsRom)(JNIEnv*, jobject) { return B(g && intvsession_has_ecs_rom(g)); }
/* Known by size and CRC-32, whatever it is called; a zip by what is in it. A
 * line for the user, "+" before it when something was imported. */
FN(jstring, romImport)(JNIEnv* env, jobject, jstring path) {
  char msg[512] = "";
  const bool ok = g && intvsession_rom_import(g, Str(env, path).c_str(), msg, sizeof msg) == 0;
  return JStr(env, (ok ? "+" : "-") + std::string(msg));
}

/* ---- picture and sound ------------------------------------------------------- */

FN(void, setSurface)(JNIEnv* env, jobject, jobject surface) {
  display::SetWindow(surface ? ANativeWindow_fromSurface(env, surface) : nullptr);
}
FN(void, setSurfaceSize)(JNIEnv*, jobject, jint w, jint h) { display::SetSize(w, h); }
FN(void, setSmooth)(JNIEnv*, jobject, jboolean smooth) {
  if (g) intvsession_set_int(g, "smooth", smooth ? 1 : 0);
  display::SetOptions(smooth);
}
FN(void, setVisible)(JNIEnv*, jobject, jboolean on) { display::SetVisible(on); }
FN(jstring, report)(JNIEnv* env, jobject) { return JStr(env, g ? display::Report() : ""); }
FN(jlong, frameCount)(JNIEnv*, jobject) { return g ? static_cast<jlong>(intvsession_frame_count(g)) : 0; }
FN(jintArray, screenshot)(JNIEnv* env, jobject) {
  if (!g) return nullptr;
  constexpr jsize n = INTVSESSION_FB_WIDTH * INTVSESSION_FB_HEIGHT;
  std::vector<uint32_t> px(n);
  uint64_t serial = 0;
  if (!intvsession_copy_frame(g, px.data(), &serial)) return nullptr;
  for (auto& p : px) p |= 0xFF000000u;
  jintArray out = env->NewIntArray(n);
  if (out) env->SetIntArrayRegion(out, 0, n, reinterpret_cast<const jint*>(px.data()));
  return out;
}
FN(void, setVolume)(JNIEnv*, jobject, jint percent) {
  if (g) intvsession_set_int(g, "volume", percent);
  AudioSetVolume(percent);
}
FN(void, setGain)(JNIEnv*, jobject, jfloat gain) { AudioSetGain(gain); }

/* ---- settings ------------------------------------------------------------------ */

FN(jint, getInt)(JNIEnv* env, jobject, jstring key, jint def) {
  return g ? intvsession_get_int(g, Str(env, key).c_str(), def) : def;
}
FN(void, setInt)(JNIEnv* env, jobject, jstring key, jint value) {
  if (g) intvsession_set_int(g, Str(env, key).c_str(), value);
}
FN(jstring, getStr)(JNIEnv* env, jobject, jstring key, jstring def) {
  const std::string d = Str(env, def);
  return JStr(env, g ? intvsession_get_str(g, Str(env, key).c_str(), d.c_str()) : d.c_str());
}
FN(void, setStr)(JNIEnv* env, jobject, jstring key, jstring value) {
  if (g) intvsession_set_str(g, Str(env, key).c_str(), Str(env, value).c_str());
}
FN(void, flush)(JNIEnv*, jobject) { if (g) intvsession_settings_flush(g); }

/* ---- input ---------------------------------------------------------------------- */

namespace {
constexpr int kSides = 4;

intvsession_pad_side Side(int side) { return static_cast<intvsession_pad_side>(side); }

/* The keyboard's disc keys that are down, on each side. The desktop lets the
 * last one win; here two at once are the direction between them. The UI thread. */
unsigned g_ways[kSides];

int Between(unsigned ways) {
  double x = 0, y = 0;
  for (int d = 0; d < INTVSESSION_DISC_POSITIONS; ++d)
    if (ways >> d & 1) {
      const double a = d * 2 * M_PI / INTVSESSION_DISC_POSITIONS;
      x += std::cos(a);
      y -= std::sin(a);
    }
  return std::hypot(x, y) < 0.1 ? -1 : intvsession_disc_from_point(x, y, 1.0);
}
}  // namespace

/* All that touch and a remote hold of one controller: bit n is key n, and the
 * disc's position or -1. */
FN(void, touch)(JNIEnv*, jobject, jint side, jint keys, jint disc) {
  if (g) intvsession_touch_set(g, Side(side), static_cast<unsigned>(keys), disc);
}
FN(void, releaseAll)(JNIEnv*, jobject) {
  for (auto& ways : g_ways) ways = 0;
  if (!g) return;
  intvsession_release_all(g);
  intvsession_ecs_keys_clear(g);
}

/* What the controls' art follows, in one call: the keys and the disc of the four
 * controllers, the ECS keyboard's 48 keys, the pad generation, running, the
 * game's CRC, the FujiNet link, the overlay generation, whether a game runs, and
 * whether the ECS is on. */
FN(void, controls)(JNIEnv* env, jobject, jintArray out) {
  jint v[17] = {};
  if (g) {
    for (int p = 0; p < kSides; ++p) {
      v[2 * p] = static_cast<jint>(intvsession_buttons_held(g, Side(p)));
      v[2 * p + 1] = intvsession_disc_held(g, Side(p));
    }
    for (int k = 0; k < INTVSESSION_ECS_KEY_PHYSICAL_COUNT; ++k)
      if (intvsession_ecs_key_held(g, static_cast<intvsession_ecs_key>(k))) v[8 + k / 32] |= static_cast<jint>(1u << k % 32);
    v[10] = static_cast<jint>(intvsession_gamepad_generation(g));
    v[13] = -1;
    if (const Machine m; m) {
      v[11] = 1;
      v[12] = static_cast<jint>(intvsession_game_crc(g));
      v[13] = intvsession_fujinet_link(g);
      v[14] = static_cast<jint>(intvsession_overlay_generation(g));
      v[15] = intvsession_overlay_game(g, nullptr, 0);
      v[16] = intvsession_ecs_on(g);
    }
  }
  env->SetIntArrayRegion(out, 0, 17, v);
}

/* A keyboard's key for the controllers. True when it is one of theirs. */
FN(jboolean, key)(JNIEnv*, jobject, jint keysym, jboolean down) {
  if (!g) return JNI_FALSE;
  const intvsession_key_mapping t = intvsession_key_from_keysym_bound(g, static_cast<uint32_t>(keysym));
  switch (t.kind) {
    case INTVSESSION_MAP_KEY: intvsession_pad_key(g, t.side, t.key, down); return JNI_TRUE;
    case INTVSESSION_MAP_DISC: {
      unsigned& ways = g_ways[t.side];
      ways = down ? ways | 1u << t.direction : ways & ~(1u << t.direction);
      intvsession_pad_disc(g, t.side, Between(ways));
      return JNI_TRUE;
    }
    case INTVSESSION_MAP_SYSACT:
      if (t.sysact == INTVSESSION_SYSACT_DEBUG_STOP) return JNI_FALSE;
      if (down) intvsession_sysaction_post(g, t.sysact);
      return JNI_TRUE;
    default: return JNI_FALSE;
  }
}

/* The same key for the ECS's keyboard, by the character it types. `host` is the
 * key's own number: its release may come with another character. */
FN(jboolean, ecsType)(JNIEnv*, jobject, jint host, jint keysym, jint ch, jboolean down) {
  if (!g) return JNI_FALSE;
  const auto sym = static_cast<uint32_t>(keysym), c = static_cast<uint32_t>(ch);
  if (down && intvsession_ecs_key_from_char(sym, c) == INTVSESSION_ECS_KEY_NONE) return JNI_FALSE;
  intvsession_ecs_key_event(g, static_cast<uint32_t>(host), sym, c, down);
  return JNI_TRUE;
}
/* One of the keyboard's 48, from the screen. */
FN(void, ecsPress)(JNIEnv*, jobject, jint key, jboolean down) {
  if (g) intvsession_ecs_key_set(g, static_cast<intvsession_ecs_key>(key), down);
}
FN(void, ecsRelease)(JNIEnv*, jobject) { if (g) intvsession_ecs_keys_clear(g); }

/* The on-screen keyboard: its size, then a cap a line,
 * "label\tshifted\tx\ty\tw\th\tkey\tflags". */
FN(jstring, keyboard)(JNIEnv* env, jobject) {
  int n = 0;
  float w = 0, h = 0;
  const intvsession_ecs_cap* caps = intvsession_ecs_layout(&n, &w, &h);
  char line[160];
  std::snprintf(line, sizeof line, "%.3f\t%.3f", w, h);
  std::string all = line;
  for (int i = 0; i < n; ++i) {
    const auto& c = caps[i];
    if (c.kind != INTVSESSION_ECS_KEYCAP) continue;
    std::snprintf(line, sizeof line, "\n%s\t%s\t%.3f\t%.3f\t%.3f\t%.3f\t%d\t%d",
                  c.label, c.shifted ? c.shifted : "", c.x, c.y, c.w, c.h, c.key, c.flags);
    all += line;
  }
  return JStr(env, all);
}

/* A key without a symbol of its own, by its place on the keyboard. */
FN(jint, keysymFromEvdev)(JNIEnv*, jobject, jint code) {
  return static_cast<jint>(intvsession_keysym_from_hid(intvsession_hid_from_evdev(static_cast<unsigned>(code))));
}
FN(jstring, keysymName)(JNIEnv* env, jobject, jint keysym) {
  char name[64] = "";
  intvsession_keysym_name(static_cast<uint32_t>(keysym), name, sizeof name);
  return JStr(env, name);
}
FN(jboolean, keyReserved)(JNIEnv*, jobject, jint keysym) {
  return B(intvsession_key_reserved(static_cast<uint32_t>(keysym)));
}

/* ---- bindings --------------------------------------------------------------------- */

FN(jint, targetCount)(JNIEnv*, jobject) { return intvsession_target_count(); }
FN(jstring, targetName)(JNIEnv* env, jobject, jint target) {
  char name[96] = "";
  intvsession_target_name(intvsession_target_from_index(target), name, sizeof name);
  return JStr(env, name);
}
FN(jint, bindingKey)(JNIEnv*, jobject, jint target) {
  return g ? static_cast<jint>(intvsession_target_binding_get(g, intvsession_target_from_index(target)).keysym) : 0;
}
FN(jint, bindingButton)(JNIEnv*, jobject, jint target) {
  return g ? intvsession_target_binding_get(g, intvsession_target_from_index(target)).button : INTVSESSION_PAD_BTN_NONE;
}
/* Both answer with the control it was taken from, or "". */
FN(jstring, bindKey)(JNIEnv* env, jobject, jint target, jint keysym) {
  char stolen[128] = "";
  if (g) intvsession_target_set_key(g, intvsession_target_from_index(target), static_cast<uint32_t>(keysym), stolen, sizeof stolen);
  return JStr(env, stolen);
}
FN(jstring, bindButton)(JNIEnv* env, jobject, jint target, jint button) {
  char stolen[128] = "";
  if (g) intvsession_target_set_button(g, intvsession_target_from_index(target), static_cast<intvsession_pad_button>(button), stolen, sizeof stolen);
  return JStr(env, stolen);
}
FN(void, bindingClear)(JNIEnv*, jobject, jint target) {
  if (g) intvsession_binding_clear(g, intvsession_target_from_index(target));
}
FN(void, bindingsReset)(JNIEnv*, jobject) { if (g) intvsession_bindings_reset(g); }
FN(jstring, padButtonName)(JNIEnv* env, jobject, jint button) { return JStr(env, intvsession_pad_button_name(static_cast<intvsession_pad_button>(button))); }

/* ---- gamepads ---------------------------------------------------------------------- */

FN(void, padAdded)(JNIEnv* env, jobject, jint device, jstring name, jstring descriptor, jboolean mapped) {
  android_pads::Added(device, Str(env, name), Str(env, descriptor), mapped);
}
FN(void, padRemoved)(JNIEnv*, jobject, jint device) { android_pads::Removed(device); }
FN(void, padButton)(JNIEnv*, jobject, jint device, jint button, jboolean down) {
  android_pads::Button(device, button, down);
}
FN(void, padAxes)(JNIEnv* env, jobject, jint device, jfloatArray axes) {
  float v[8] = {};
  env->GetFloatArrayRegion(axes, 0, 8, v);
  android_pads::Axes(device, v);
}
FN(void, padsRelease)(JNIEnv*, jobject) { android_pads::ReleaseAll(); }

FN(jint, padCount)(JNIEnv*, jobject) { const Machine m; return m ? intvsession_gamepad_count(g) : 0; }
FN(jstring, padName)(JNIEnv* env, jobject, jint i) {
  char name[128] = "";
  if (const Machine m; m) intvsession_gamepad_name(g, i, name, sizeof name);
  return JStr(env, name);
}
FN(void, padAssign)(JNIEnv*, jobject, jint i, jint side) { if (const Machine m; m) intvsession_gamepad_assign(g, i, side); }
FN(jint, padAssignment)(JNIEnv*, jobject, jint i) { const Machine m; return m ? intvsession_gamepad_assignment(g, i) : -1; }
FN(jint, padSide)(JNIEnv*, jobject, jint i) { const Machine m; return m ? intvsession_gamepad_effective_side(g, i) : -1; }
FN(jstring, padEvent)(JNIEnv* env, jobject) {
  char text[160] = "";
  if (g) intvsession_gamepad_last_event(g, text, sizeof text);
  return JStr(env, text);
}
FN(void, captureBegin)(JNIEnv*, jobject) { if (const Machine m; m) intvsession_gamepad_capture_begin(g); }
FN(void, captureCancel)(JNIEnv*, jobject) { if (const Machine m; m) intvsession_gamepad_capture_cancel(g); }
/* The captured button, or -2 while there is none. */
FN(jint, capturePoll)(JNIEnv*, jobject) {
  intvsession_pad_button button;
  const Machine m;
  return m && intvsession_gamepad_capture_poll(g, &button) ? button : -2;
}

/* The system actions that a key or a pad's button asked for: bit n is
 * intvsession_sysaction n. */
FN(jint, takeSysaction)(JNIEnv*, jobject) {
  jint asked = 0;
  for (intvsession_sysaction act; g && intvsession_sysaction_take(g, &act);) asked |= 1 << act;
  return asked;
}

/* ---- the keypad's overlay cards ------------------------------------------------------ */

FN(jint, cardCount)(JNIEnv*, jobject) { return intvsession_overlay_count(); }
FN(jstring, cardTitle)(JNIEnv* env, jobject, jint card) { return JStr(env, intvsession_overlay_title(card)); }
/* What the game was recognised as, or -1. */
FN(jint, cardAuto)(JNIEnv*, jobject) { return g ? intvsession_overlay_auto(g) : -1; }
/* This game's pick: -1 automatic, -2 none, or a card. */
FN(jint, cardChoice)(JNIEnv*, jobject) { return g ? intvsession_overlay_choice(g) : -1; }
FN(void, cardChoose)(JNIEnv*, jobject, jint choice) { if (g) intvsession_overlay_choose(g, choice); }
/* The image on a controller, or -1; and its file, "name\tx0\ty0\tx1\ty1". */
FN(jint, cardImage)(JNIEnv*, jobject, jint side) { return g ? intvsession_overlay_image(g, side) : -1; }
FN(jstring, cardFile)(JNIEnv* env, jobject, jint image) {
  int crop[4];
  const char* file = intvsession_overlay_file(image, crop);
  if (!file) return nullptr;
  char line[128];
  std::snprintf(line, sizeof line, "%s\t%d\t%d\t%d\t%d", file, crop[0], crop[1], crop[2], crop[3]);
  return JStr(env, line);
}
/* The running game's name, or "" in CONFIG. */
FN(jstring, gameName)(JNIEnv* env, jobject) {
  char name[256] = "";
  if (const Machine m; m) intvsession_overlay_game(g, name, sizeof name);
  return JStr(env, name);
}

/* ---- FujiNet -------------------------------------------------------------------------- */

FN(jboolean, fujinetRunning)(JNIEnv*, jobject) { return B(g && intvsession_fujinet_running(g)); }
FN(jboolean, fujinetExternal)(JNIEnv*, jobject) { return B(g && intvsession_fujinet_external(g)); }
FN(jstring, fujinetEndpoint)(JNIEnv* env, jobject) { return JStr(env, g ? intvsession_boip_endpoint(g) : ""); }
FN(jstring, webUiUrl)(JNIEnv* env, jobject) { return JStr(env, g ? intvsession_fujinet_webui_url(g) : ""); }
FN(jstring, fujinetLog)(JNIEnv* env, jobject) {
  std::vector<char> text(256 * 1024);
  if (g) intvsession_fujinet_copy_log(g, text.data(), static_cast<int>(text.size()));
  return JStr(env, text.data());
}
FN(jboolean, fujinetRestart)(JNIEnv*, jobject) {
  const std::shared_lock lock(g_machine);
  return B(g && intvsession_fujinet_restart(g) == 0);
}
/* FujiNet's own web page restarts it by ending it. */
FN(jboolean, fujinetEnded)(JNIEnv*, jobject) { const Machine m; return B(m && intvsession_fujinet_ended(g)); }
FN(jboolean, validHostPort)(JNIEnv* env, jobject, jstring text) {
  char host[80];
  int port;
  return B(intvsession_parse_hostport(Str(env, text).c_str(), host, sizeof host, &port) == 0);
}
