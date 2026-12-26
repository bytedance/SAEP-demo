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

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Pattern;

/** Bounded in-memory event history for one Application process. */
final class AgentOperationSession {
    static final String ACTION =
            "com.aiassistant.agentrobots.action.AGENT_OPERATION_STATUS_CHANGED";
    static final String EXTRA_AGENT_UUID = "agent_uuid";
    static final String EXTRA_STATUS = "status";
    static final int MAX_EVENTS = 200;

    private static final int SYSTEM_UID = 1000;
    private static final Pattern UUID_PATTERN = Pattern.compile("[0-9a-fA-F]{64}");

    private final long startedAtMillis;
    private final ArrayDeque<Event> events = new ArrayDeque<>();
    private long totalCount;
    private long startCount;
    private long stopCount;

    AgentOperationSession(long startedAtMillis) {
        this.startedAtMillis = startedAtMillis;
    }

    synchronized boolean record(String action, String agentUuid, String status,
            int senderUid, String senderPackage, long receivedAtMillis) {
        if (!isValidEvent(action, agentUuid, status, senderUid)) {
            return false;
        }

        totalCount++;
        if ("start".equals(status)) {
            startCount++;
        } else if ("stop".equals(status)) {
            stopCount++;
        }
        if (events.size() == MAX_EVENTS) {
            events.removeFirst();
        }
        events.addLast(new Event(totalCount, action, agentUuid, status,
                senderUid, senderPackage, receivedAtMillis));
        return true;
    }

    private static boolean isValidEvent(String action, String agentUuid, String status,
            int senderUid) {
        return senderUid == SYSTEM_UID && ACTION.equals(action)
                && agentUuid != null && UUID_PATTERN.matcher(agentUuid).matches()
                && status != null && !status.isEmpty() && status.length() <= 32;
    }

    synchronized Snapshot snapshot() {
        return new Snapshot(startedAtMillis, totalCount, startCount, stopCount,
                Collections.unmodifiableList(new ArrayList<>(events)));
    }

    static final class Snapshot {
        final long startedAtMillis;
        final long totalCount;
        final long startCount;
        final long stopCount;
        final List<Event> events;

        Snapshot(long startedAtMillis, long totalCount, long startCount, long stopCount,
                List<Event> events) {
            this.startedAtMillis = startedAtMillis;
            this.totalCount = totalCount;
            this.startCount = startCount;
            this.stopCount = stopCount;
            this.events = events;
        }
    }

    static final class Event {
        final long sequence;
        final String action;
        final String agentUuid;
        final String status;
        final int senderUid;
        final String senderPackage;
        final long receivedAtMillis;

        Event(long sequence, String action, String agentUuid, String status,
                int senderUid, String senderPackage, long receivedAtMillis) {
            this.sequence = sequence;
            this.action = action;
            this.agentUuid = agentUuid;
            this.status = status;
            this.senderUid = senderUid;
            this.senderPackage = senderPackage;
            this.receivedAtMillis = receivedAtMillis;
        }
    }
}
