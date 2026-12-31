/*
 * debug_none -- the debugger's side of the session, in an app without one.
 *
 * Copyright (C) 2026 Thomas Cherryhomes
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
#include <stddef.h>

#include "intvdebug.h"

intvdebug *intvdebug_get(void) { return NULL; }
void intvdebug_set_engaged(intvdebug *d, int on) { (void)d; (void)on; }
void intvdebug_pause(intvdebug *d) { (void)d; }
