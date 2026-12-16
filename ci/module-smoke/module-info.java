// SPDX-License-Identifier: MIT OR LGPL-2.1-or-later OR GPL-2.0-or-later
// A module that uses the client on the module path, as a modular application would (CI's module test).
module smoke {
    requires earth.exponential.client;
    requires jdk.httpserver;
}
