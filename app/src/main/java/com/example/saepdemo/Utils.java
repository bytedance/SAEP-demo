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

import android.util.Log;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class Utils {
    static final String PROPERTY_NAME = "ro.os.ota.version";
    private static final int[] MIN_AGENT_NOTIFICATION_VERSION = {2, 6, 0};
    private static final Pattern VERSION =
            Pattern.compile("^([0-9]+)\\.([0-9]+)\\.([0-9]+)(?:[.-].*)?$");

    private Utils() {}

    static String getVersion() {
        try {
            // Build has no public field for the OEM OTA version.
            Object value = Class.forName("android.os.SystemProperties")
                    .getMethod("get", String.class).invoke(null, PROPERTY_NAME);
            return value instanceof String ? ((String) value).trim() : "";
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            Log.w("Utils", "Unable to read " + PROPERTY_NAME, e);
            return "";
        }
    }

    // Compare only major.minor.patch; ignore the remaining OTA build suffix.
    static boolean supportsAgentNotifications(String otaVersion) {
        if (otaVersion == null) {
            return false;
        }
        Matcher matcher = VERSION.matcher(otaVersion.trim());
        if (!matcher.matches()) {
            return false;
        }
        int[] version = new int[MIN_AGENT_NOTIFICATION_VERSION.length];
        try {
            for (int i = 0; i < version.length; i++) {
                version[i] = Integer.parseInt(matcher.group(i + 1));
            }
        } catch (NumberFormatException e) {
            return false;
        }
        for (int i = 0; i < version.length; i++) {
            if (version[i] != MIN_AGENT_NOTIFICATION_VERSION[i]) {
                return version[i] > MIN_AGENT_NOTIFICATION_VERSION[i];
            }
        }
        return true;
    }
}
