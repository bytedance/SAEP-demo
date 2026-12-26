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
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Process;
import android.util.Log;

// ObricUI 2.6.0+ guarantees Android 16+; use the application's OTA version gate.
@TargetApi(36)
public final class AgentOperationReceiver extends BroadcastReceiver {
    private static final String TAG = "AgentOperationReceiver";

    @Override
    public void onReceive(Context context, Intent intent) {
        SaepDemoApplication application =
                (SaepDemoApplication) context.getApplicationContext();
        if (intent == null
                || !application.isAgentNotificationVersionSupported()
                || !AgentOperationSession.ACTION.equals(intent.getAction())) {
            return;
        }
        // Verify that the broadcast comes from the system (UID 1000) to prevent forged broadcasts.
        int senderUid = getSentFromUid();
        if (senderUid != Process.SYSTEM_UID) {
            return;
        }
        try {
            String agentUuid = intent.getStringExtra(AgentOperationSession.EXTRA_AGENT_UUID);
            String status = intent.getStringExtra(AgentOperationSession.EXTRA_STATUS);
            String senderPackage = getSentFromPackage();
            // Keep the bounded history only for this Application process.
            if (application.recordAgentOperation(intent.getAction(), agentUuid,
                    status, senderUid, senderPackage, System.currentTimeMillis())) {
                Log.d(TAG, "action=" + intent.getAction()
                        + " agent_uuid=" + agentUuid
                        + " target_package=" + context.getPackageName()
                        + " status=" + status
                        + " sender_uid=" + senderUid);
            }
        } catch (RuntimeException e) {
            Log.w(TAG, "Unable to read agent operation broadcast", e);
        }
    }
}
