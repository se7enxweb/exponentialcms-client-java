// SPDX-License-Identifier: MIT OR LGPL-2.1-or-later OR GPL-2.0-or-later
/**
 * The Exponential content REST API client: {@link earth.exponential.client.ExponentialClient}, the generated
 * operations ({@code earth.exponential.client.api}), value types ({@code earth.exponential.client.model}) and
 * problem exceptions ({@code earth.exponential.client.error}).
 */
module earth.exponential.client {
    requires transitive java.net.http;
    // named explicitly: on some JDKs Jackson's jars are automatic modules, which do not pass their own requires on
    requires transitive com.fasterxml.jackson.annotation;
    requires transitive com.fasterxml.jackson.core;
    requires transitive com.fasterxml.jackson.databind;
    requires com.fasterxml.jackson.datatype.jsr310;

    exports earth.exponential.client;
    exports earth.exponential.client.api;
    exports earth.exponential.client.error;
    exports earth.exponential.client.model;
    // the value types are read and written by Jackson only through their public constructors and accessors; the
    // package is open to it as well, so that a later Jackson that looks at the private fields finds them readable
    opens earth.exponential.client.model to com.fasterxml.jackson.databind;
}
