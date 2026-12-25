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

import org.junit.jupiter.api.Test;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for {@link FormToken}.
 */
public class FormTokenTest
{
    /**
     * Verifies that the token is reused, so that forms in several tabs of the same session all remain usable.
     */
    @Test
    public void testTokenIsReusedWithinSession()
    {
        // Setup test fixture.
        final HttpSession session = session();

        // Execute system under test.
        final String first = FormToken.get(request("GET", session, null));
        final String second = FormToken.get(request("GET", session, null));

        // Verify result.
        assertEquals(first, second, "The token should not change during a session, as that would invalidate forms that are open in other tabs.");
        assertEquals(32, first.length(), "The token does not have the expected length.");
    }

    /**
     * Verifies that every session has a token of its own.
     */
    @Test
    public void testTokenDiffersBetweenSessions()
    {
        // Setup test fixture.
        final HttpSession sessionA = session();
        final HttpSession sessionB = session();

        // Execute system under test.
        final String tokenA = FormToken.get(request("GET", sessionA, null));
        final String tokenB = FormToken.get(request("GET", sessionB, null));

        // Verify result.
        assertNotEquals(tokenA, tokenB, "Two sessions should not share the same token.");
    }

    /**
     * Verifies that a submitted form that has the token of its session is accepted.
     */
    @Test
    public void testAcceptsTokenOfSameSession()
    {
        // Setup test fixture.
        final HttpSession session = session();
        final String token = FormToken.get(request("GET", session, null));

        // Execute system under test.
        final boolean result = FormToken.isValid(request("POST", session, token), "test");

        // Verify result.
        assertTrue(result, "A form that is submitted with the token of its own session should have been accepted.");
    }

    /**
     * Verifies that a submitted form without a token is refused.
     */
    @Test
    public void testRefusesMissingToken()
    {
        // Setup test fixture.
        final HttpSession session = session();
        FormToken.get(request("GET", session, null));

        // Execute system under test.
        final boolean result = FormToken.isValid(request("POST", session, null), "test");

        // Verify result.
        assertFalse(result, "A form that is submitted without a token should have been refused.");
    }

    /**
     * Verifies that a submitted form with an incorrect token is refused.
     */
    @Test
    public void testRefusesWrongToken()
    {
        // Setup test fixture.
        final HttpSession session = session();
        FormToken.get(request("GET", session, null));

        // Execute system under test.
        final boolean result = FormToken.isValid(request("POST", session, "wrong"), "test");

        // Verify result.
        assertFalse(result, "A form that is submitted with an incorrect token should have been refused.");
    }

    /**
     * Verifies that a token is not accepted in another session than the one that it was issued in.
     */
    @Test
    public void testRefusesTokenOfOtherSession()
    {
        // Setup test fixture.
        final HttpSession session = session();
        FormToken.get(request("GET", session, null));
        final String otherToken = FormToken.get(request("GET", session(), null));

        // Execute system under test.
        final boolean result = FormToken.isValid(request("POST", session, otherToken), "test");

        // Verify result.
        assertFalse(result, "A form that is submitted with the token of another session should have been refused.");
    }

    /**
     * Verifies that a request that is not a form submission is refused, even when it has the correct token.
     */
    @Test
    public void testRefusesGet()
    {
        // Setup test fixture.
        final HttpSession session = session();
        final String token = FormToken.get(request("GET", session, null));

        // Execute system under test.
        final boolean result = FormToken.isValid(request("GET", session, token), "test");

        // Verify result.
        assertFalse(result, "A GET request should have been refused, as only form submissions may change something.");
    }

    /**
     * Verifies that a request is refused if its session never had a token, whether or not the request has one.
     */
    @Test
    public void testRefusesWhenNoTokenWasIssued()
    {
        // Setup test fixture.
        final HttpServletRequest emptySession = request("POST", session(), "");
        final HttpServletRequest noToken = request("POST", session(), null);
        final HttpServletRequest noSession = request("POST", null, "token");

        // Execute system under test.
        final boolean emptySessionResult = FormToken.isValid(emptySession, "test");
        final boolean noTokenResult = FormToken.isValid(noToken, "test");
        final boolean noSessionResult = FormToken.isValid(noSession, "test");

        // Verify result.
        assertFalse(emptySessionResult, "A request with an empty token should have been refused, as no token was issued in its session.");
        assertFalse(noTokenResult, "A request without a token should have been refused, as no token was issued in its session.");
        assertFalse(noSessionResult, "A request without a session should have been refused.");
    }

    /**
     * Creates a minimal HTTP session that only stores attributes.
     */
    private static HttpSession session()
    {
        final Map<String, Object> attributes = new HashMap<>();
        return (HttpSession) Proxy.newProxyInstance(FormTokenTest.class.getClassLoader(), new Class<?>[]{HttpSession.class}, (proxy, method, args) ->
            switch (method.getName()) {
                case "getAttribute" -> attributes.get((String) args[0]);
                case "setAttribute" -> attributes.put((String) args[0], args[1]);
                default -> throw new UnsupportedOperationException(method.getName());
            });
    }

    /**
     * Creates a minimal HTTP request.
     */
    private static HttpServletRequest request(final String httpMethod, final HttpSession session, final String token)
    {
        return (HttpServletRequest) Proxy.newProxyInstance(FormTokenTest.class.getClassLoader(), new Class<?>[]{HttpServletRequest.class}, (proxy, method, args) ->
            switch (method.getName()) {
                case "getMethod" -> httpMethod;
                case "getSession" -> session;
                case "getParameter" -> FormToken.PARAMETER_NAME.equals(args[0]) ? token : null;
                case "getRemoteAddr" -> "192.0.2.1";
                default -> throw new UnsupportedOperationException(method.getName());
            });
    }
}
