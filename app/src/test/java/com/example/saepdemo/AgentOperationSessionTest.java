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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public final class AgentOperationSessionTest {
    private static final String UUID =
            "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef";

    @Test
    public void keepsBothStartAndStopAndIndependentSnapshots() {
        AgentOperationSession session = new AgentOperationSession(10L);
        assertTrue(record(session, "start", 1000));
        AgentOperationSession.Snapshot beforeStop = session.snapshot();
        assertTrue(record(session, "stop", 1000));

        AgentOperationSession.Snapshot afterStop = session.snapshot();
        assertEquals(1, beforeStop.events.size());
        assertEquals(2, afterStop.events.size());
        assertEquals("start", afterStop.events.get(0).status);
        assertEquals("stop", afterStop.events.get(1).status);
        assertEquals(1L, afterStop.startCount);
        assertEquals(1L, afterStop.stopCount);
        assertEquals(10L, afterStop.startedAtMillis);
    }

    @Test
    public void rejectsUntrustedSendersAndMalformedPayloads() {
        AgentOperationSession session = new AgentOperationSession(0L);
        assertFalse(record(session, "start", 2000));
        assertFalse(record(session, "start", -1));
        assertFalse(session.record("unrelated.action", UUID, "start", 1000, "android", 1L));
        assertFalse(session.record(AgentOperationSession.ACTION, null, "start",
                1000, "android", 1L));
        assertFalse(session.record(AgentOperationSession.ACTION, "invalid", "start",
                1000, "android", 1L));
        assertFalse(record(session, null, 1000));
        assertFalse(record(session, "", 1000));
        assertFalse(record(session, "123456789012345678901234567890123", 1000));
        assertEquals(0L, session.snapshot().totalCount);
    }

    @Test
    public void preservesExtendedStatusWithoutCountingItAsStartOrStop() {
        AgentOperationSession session = new AgentOperationSession(0L);
        assertTrue(record(session, "custom_event", 1000));
        assertEquals("custom_event", session.snapshot().events.get(0).status);
        assertEquals(0L, session.snapshot().startCount);
        assertEquals(0L, session.snapshot().stopCount);
    }

    @Test
    public void boundsHistoryButKeepsSessionCountersAndResetsForANewProcess() {
        AgentOperationSession session = new AgentOperationSession(0L);
        for (int i = 0; i < AgentOperationSession.MAX_EVENTS + 3; i++) {
            assertTrue(record(session, i % 2 == 0 ? "start" : "stop", 1000));
        }
        AgentOperationSession.Snapshot snapshot = session.snapshot();
        assertEquals(AgentOperationSession.MAX_EVENTS, snapshot.events.size());
        assertEquals(AgentOperationSession.MAX_EVENTS + 3L, snapshot.totalCount);
        assertEquals(4L, snapshot.events.get(0).sequence);
        assertEquals(snapshot.totalCount, snapshot.startCount + snapshot.stopCount);

        AgentOperationSession.Snapshot newProcess =
                new AgentOperationSession(20L).snapshot();
        assertTrue(newProcess.events.isEmpty());
        assertEquals(0L, newProcess.totalCount);
        assertEquals(20L, newProcess.startedAtMillis);
    }

    private boolean record(AgentOperationSession session, String status, int senderUid) {
        return session.record(AgentOperationSession.ACTION, UUID, status,
                senderUid, "android", 100L);
    }
}
