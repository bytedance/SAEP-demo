/*
 * Copyright (c) 2026 ByteDance Ltd. and/or its affiliates.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.example.saepdemo;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public final class UtilsTest {
    @Test
    public void acceptsMinimumVersionAndOtaSuffix() {
        assertTrue(Utils.supportsAgentNotifications("2.6.0"));
        assertTrue(Utils.supportsAgentNotifications("2.6.0.0-ut"));
        assertTrue(Utils.supportsAgentNotifications(
                "2.7.0.0-ut-20261119-060456-NIGHTLY-user-PIKE-b2779-WWX36xxx-userroot"));
        assertTrue(Utils.supportsAgentNotifications(" 2.7.0-release "));
    }

    @Test
    public void comparesNumericComponentsInOrder() {
        assertTrue(Utils.supportsAgentNotifications("2.10.0"));
        assertTrue(Utils.supportsAgentNotifications("3.0.0"));
        assertTrue(Utils.supportsAgentNotifications("2.6.1"));
        assertFalse(Utils.supportsAgentNotifications("2.5.99"));
        assertFalse(Utils.supportsAgentNotifications("1.99.99"));
    }

    @Test
    public void rejectsMissingPropertyAndVendorBuildNumbers() {
        assertFalse(Utils.supportsAgentNotifications(null));
        assertFalse(Utils.supportsAgentNotifications(""));
        assertFalse(Utils.supportsAgentNotifications(" "));
        assertFalse(Utils.supportsAgentNotifications("WWX36xxx"));
        assertFalse(Utils.supportsAgentNotifications("11"));
    }

    @Test
    public void rejectsMalformedAndOverflowingComponents() {
        assertFalse(Utils.supportsAgentNotifications("2.7"));
        assertFalse(Utils.supportsAgentNotifications("2.7.0release"));
        assertFalse(Utils.supportsAgentNotifications("v2.7.0"));
        assertFalse(Utils.supportsAgentNotifications("-2.7.0"));
        assertFalse(Utils.supportsAgentNotifications("2.2147483648.0"));
        assertFalse(Utils.supportsAgentNotifications("2147483648.0.0"));
    }
}
