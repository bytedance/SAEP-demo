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

import android.annotation.TargetApi;
import android.app.Application;
import android.content.Context;
import android.content.IntentFilter;
import android.os.Handler;
import android.os.Looper;
import android.os.Process;
import android.util.Log;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class SaepDemoApplication extends Application {
    private static final String TAG = "SaepDemoApplication";
    private final AgentOperationSession agentOperationSession =
            new AgentOperationSession(System.currentTimeMillis());
    private final List<Runnable> listeners = new ArrayList<>();
    private final ExecutorService identityExecutor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final Map<String, AgentIdentity> identities = new LinkedHashMap<>();
    private final Set<String> pendingIdentities = new HashSet<>();
    private final AgentOperationReceiver agentOperationReceiver = new AgentOperationReceiver();
    private boolean agentOperationReceiverRegistered;
    private boolean agentNotificationVersionSupported;

    @Override
    public void onCreate() {
        super.onCreate();
        String version = Utils.getVersion();
        agentNotificationVersionSupported =
                Utils.supportsAgentNotifications(version);
        if (agentNotificationVersionSupported) {
            registerAgentOperationReceiver();
        }
    }

    // The OTA gate guarantees Android 16+. Register once for the Application lifetime.
    @TargetApi(36)
    private void registerAgentOperationReceiver() {
        try {
            registerReceiver(agentOperationReceiver,
                    new IntentFilter(AgentOperationSession.ACTION), Context.RECEIVER_NOT_EXPORTED);
            agentOperationReceiverRegistered = true;
            Log.d(TAG, "Dynamic Agent operation receiver registered"
                    + " action=" + AgentOperationSession.ACTION + " pid=" + Process.myPid());
        } catch (RuntimeException e) {
            Log.e(TAG, "Unable to register Agent operation receiver", e);
        }
    }

    boolean isAgentNotificationVersionSupported() {
        return agentNotificationVersionSupported;
    }

    AgentOperationSession.Snapshot getAgentOperationSnapshot() {
        return agentOperationSession.snapshot();
    }

    boolean isAgentOperationReceiverRegistered() {
        return agentOperationReceiverRegistered;
    }

    boolean recordAgentOperation(String action, String agentUuid, String status,
            int senderUid, String senderPackage, long receivedAtMillis) {
        if (!agentOperationSession.record(
                action, agentUuid, status, senderUid, senderPackage, receivedAtMillis)) {
            return false;
        }
        notifyListeners();
        resolveAgentIdentity(agentUuid);
        return true;
    }

    AgentIdentity getAgentIdentity(String agentUuid) {
        return identities.get(agentUuid);
    }

    // Resolve the registry asynchronously; the broadcast itself contains only UUID and status.
    // Cache identities in memory for this process, with the same bound as the event history.
    private void resolveAgentIdentity(final String agentUuid) {
        if (identities.containsKey(agentUuid) || !pendingIdentities.add(agentUuid)) {
            return;
        }
        identityExecutor.execute(new Runnable() {
            @Override
            public void run() {
                AgentIdentity identity;
                try {
                    SaepFrameworkClient.CallResult result =
                            new SaepFrameworkClient(SaepDemoApplication.this)
                                    .getAgentInfo(agentUuid);
                    identity = AgentIdentity.fromResult(result);
                } catch (RuntimeException e) {
                    identity = AgentIdentity.unavailable("Agent registry query failed");
                    Log.w(TAG, "Unable to resolve Agent identity", e);
                }
                final AgentIdentity resolved = identity;
                mainHandler.post(new Runnable() {
                    @Override
                    public void run() {
                        pendingIdentities.remove(agentUuid);
                        if (identities.size() == AgentOperationSession.MAX_EVENTS) {
                            identities.remove(identities.keySet().iterator().next());
                        }
                        identities.put(agentUuid, resolved);
                        Log.d(TAG, "Agent registry lookup uuid=" + agentUuid
                                + " name=" + resolved.name + " package=" + resolved.packageName
                                + " error=" + resolved.error);
                        notifyListeners();
                    }
                });
            }
        });
    }

    void addAgentOperationListener(Runnable listener) {
        if (!listeners.contains(listener)) {
            listeners.add(listener);
        }
    }

    void removeAgentOperationListener(Runnable listener) {
        listeners.remove(listener);
    }

    // Broadcasts and Activity lifecycle callbacks all run on the main thread.
    private void notifyListeners() {
        for (Runnable listener : new ArrayList<>(listeners)) {
            listener.run();
        }
    }

    static final class AgentIdentity {
        final String name;
        final String packageName;
        final String signatureHash;
        final String error;

        private AgentIdentity(String name, String packageName, String signatureHash,
                String error) {
            this.name = name;
            this.packageName = packageName;
            this.signatureHash = signatureHash;
            this.error = error;
        }

        static AgentIdentity fromResult(SaepFrameworkClient.CallResult result) {
            if (!result.success) {
                return unavailable(result.message);
            }
            try {
                JSONObject info = new JSONObject(result.message);
                return new AgentIdentity(info.optString("agentName", ""),
                        info.optString("packageName", ""), info.optString("signatureHash", ""),
                        null);
            } catch (JSONException e) {
                return unavailable("Agent registry returned an unsupported identity format");
            }
        }

        static AgentIdentity unavailable(String error) {
            return new AgentIdentity("", "", "", error);
        }
    }
}
