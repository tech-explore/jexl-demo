package org.xplore.bluesky.poc.notification.rendering;

import org.apache.commons.jexl3.JexlBuilder;
import org.apache.commons.jexl3.JexlEngine;
import org.apache.commons.jexl3.introspection.JexlPermissions;
import org.apache.commons.jexl3.introspection.JexlSandbox;

/** Deny-by-default JEXL candidate. Still requires adversarial PoC validation. */
public final class RestrictedJexlEngine {
    private RestrictedJexlEngine() { }

    public static JexlEngine create() {
        // JexlPermissions controls class-level permissions, but is not a complete
        // restriction on instance introspection. The sandbox independently denies
        // property and method access for every class unless explicitly allowlisted.
        // Do not add broad allowlists; introduce narrowly scoped entries only after
        // dedicated security tests prove the required operations safe.
        JexlSandbox sandbox = new JexlSandbox(false);

        return new JexlBuilder()
                .permissions(JexlPermissions.NONE)
                .sandbox(sandbox)
                .strict(true)
                .silent(false)
                .debug(false)
                .create();
    }
}
