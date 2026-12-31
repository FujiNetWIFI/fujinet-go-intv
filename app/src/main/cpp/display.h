/*
 * display -- the picture: OpenGL ES on a render thread of its own, and the
 * display's clock.
 *
 *   vsync tick -> the machine runs one frame -> its publish wakes the render
 *   thread -> upload, draw, swap: on the panel at the next vsync.
 *
 * The Choreographer's ticks come in on a small looper thread. Every Nth
 * (N is 2 on a 120 Hz panel) starts a frame of the machine while that stream is
 * near the machine's own rate; on a panel with no such N the wall clock does
 * (pacer.h). An unchanged picture is
 * not drawn, and while the app is hidden there are neither ticks nor draws:
 * the machine goes on, for the network.
 *
 * Copyright (C) 2026 Thomas Cherryhomes
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
#pragma once

#include <android/native_window.h>

#include <string>

struct intvsession;

namespace display {

/* Once, after the session exists; the threads then live as long as the app. */
void Start(intvsession* s);

/* The window to draw on; takes over the caller's reference. Null returns only
 * when the old window is no longer in use. */
void SetWindow(ANativeWindow* window);
void SetSize(int width, int height);
void SetOptions(bool smooth);
void SetVisible(bool visible);

/* Around the machine's life: its pacing, its sound's way out, its priority and
 * the performance hint. Call the first before the session starts a machine. */
void MachineStarting();
void MachineStopped();

/* Numbers since the last call, one line, for the log and the tests. */
std::string Report();

}  // namespace display
