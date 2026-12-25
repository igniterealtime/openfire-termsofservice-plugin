/*
 * Copyright (C) 2026 Ignite Realtime Foundation. All rights reserved.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.igniterealtime.openfire.plugin.termsofservice.admin;

import org.jivesoftware.util.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.annotation.Nonnull;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/**
 * The token that ties a form of this plugin's admin console pages to the HTTP session in which the form was shown.
 *
 * The pages of Openfire itself keep such a token in a cookie that is shared by all pages, and replace it every time
 * that a page is shown. Opening another page would then invalidate a form that is still open. The token that is
 * managed by this class is kept in the HTTP session, under a name that is specific to this plugin, and does not change
 * for as long as the session exists.
 */
public final class FormToken
{
    private static final Logger Log = LoggerFactory.getLogger(FormToken.class);

    /** The name of the request parameter (and thus of the form field) that carries the token. */
    public static final String PARAMETER_NAME = "csrf";

    /** The name of the HTTP session attribute that holds the token. */
    static final String SESSION_ATTRIBUTE_NAME = "termsofservice.csrf";

    private static final int TOKEN_LENGTH = 32;

    /** Not intended to be instantiated. */
    private FormToken()
    {
    }

    /**
     * Returns the token of the session that a request belongs to, creating one if the session does not have one yet.
     *
     * @param request the request for which a page is being shown (cannot be null).
     * @return the token to include in every form on that page (never null).
     */
    @Nonnull
    public static synchronized String get(@Nonnull final HttpServletRequest request)
    {
        final HttpSession session = request.getSession();
        String token = (String) session.getAttribute(SESSION_ATTRIBUTE_NAME);
        if (token == null) {
            token = StringUtils.randomString(TOKEN_LENGTH);
            session.setAttribute(SESSION_ATTRIBUTE_NAME, token);
        }
        return token;
    }

    /**
     * Verifies that a request to change something is a form submission that carries the token of its own session. When
     * this method returns false, the request must not change anything.
     *
     * @param request the request to verify (cannot be null).
     * @param action a short name of the requested action, used for logging (cannot be null).
     * @return true if the requested action can be performed, false if it must be refused.
     */
    public static boolean isValid(@Nonnull final HttpServletRequest request, @Nonnull final String action)
    {
        final HttpSession session = request.getSession(false);
        final String expected = session == null ? null : (String) session.getAttribute(SESSION_ATTRIBUTE_NAME);
        final String provided = request.getParameter(PARAMETER_NAME);

        final String reason;
        if (!"POST".equals(request.getMethod())) {
            reason = "it is not a POST request";
        } else if (expected == null) {
            reason = "no token has been issued in this session";
        } else if (provided == null) {
            reason = "it does not have a token";
        } else if (!MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8), provided.getBytes(StandardCharsets.UTF_8))) {
            reason = "its token is not the token of this session";
        } else {
            return true;
        }
        Log.debug("Refusing admin console action '{}' requested from {}: {}.", action, request.getRemoteAddr(), reason);
        return false;
    }
}
