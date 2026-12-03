// Netlify Serverless Function: Secure HTTPS Bridge for AI Mobile Agent 2.0 Android APK
// Optional environment variable in Netlify Dashboard:
//   AGENT_BRIDGE_TOKEN = <your-shared-bearer-secret>

let latestDeviceSnapshot = null;
let commandQueue = [];

const corsHeaders = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Methods": "GET, POST, OPTIONS",
  "Access-Control-Allow-Headers": "Content-Type, Authorization",
  "Content-Type": "application/json"
};

function isAuthorized(headers) {
  const configuredToken = process.env.AGENT_BRIDGE_TOKEN;
  if (!configuredToken || configuredToken.trim() === "") {
    return true;
  }
  const authHeader = headers.authorization || headers.Authorization || "";
  return authHeader === `Bearer ${configuredToken.trim()}`;
}

export async function handler(event) {
  if (event.httpMethod === "OPTIONS") {
    return { statusCode: 204, headers: corsHeaders, body: "" };
  }

  if (!isAuthorized(event.headers || {})) {
    return {
      statusCode: 401,
      headers: corsHeaders,
      body: JSON.stringify({ ok: false, message: "Unauthorized bridge token" })
    };
  }

  const action = event.queryStringParameters?.action || "sync";

  try {
    if (event.httpMethod === "GET") {
      if (action === "commands") {
        return {
          statusCode: 200,
          headers: corsHeaders,
          body: JSON.stringify({
            ok: true,
            serverTime: Date.now(),
            pendingCommands: commandQueue.filter((c) => c.status === "pending")
          })
        };
      }
      return {
        statusCode: 200,
        headers: corsHeaders,
        body: JSON.stringify({
          ok: true,
          serverTime: Date.now(),
          device: latestDeviceSnapshot,
          commands: commandQueue.slice(-20).reverse()
        })
      };
    }

    if (event.httpMethod === "POST") {
      const payload = JSON.parse(event.body || "{}");

      if (action === "queue") {
        const text = String(payload.commandText || "").trim();
        if (!text) {
          return {
            statusCode: 400,
            headers: corsHeaders,
            body: JSON.stringify({ ok: false, message: "commandText is required" })
          };
        }
        const cmd = {
          id: `cmd_${Date.now()}_${Math.random().toString(36).slice(2, 7)}`,
          commandText: text,
          language: payload.language || "auto",
          createdAt: Date.now(),
          status: "pending"
        };
        commandQueue.push(cmd);
        return {
          statusCode: 200,
          headers: corsHeaders,
          body: JSON.stringify({ ok: true, message: "Command queued for Android APK", command: cmd })
        };
      }

      if (action === "ack") {
        const cmdId = payload.commandId;
        const idx = commandQueue.findIndex((c) => c.id === cmdId);
        if (idx >= 0) {
          commandQueue[idx].status = payload.status || "executed";
          commandQueue[idx].detail = payload.detail || "";
        }
        return {
          statusCode: 200,
          headers: corsHeaders,
          body: JSON.stringify({ ok: true, message: "Command acknowledged" })
        };
      }

      // Default: Android APK telemetry & notification sync
      latestDeviceSnapshot = {
        ...payload,
        receivedAt: Date.now()
      };
      const pending = commandQueue.filter((c) => c.status === "pending");
      return {
        statusCode: 200,
        headers: corsHeaders,
        body: JSON.stringify({
          ok: true,
          message: `Synced ${payload.deviceModel || "Android"} (${payload.activeTaskCount || 0} tasks)`,
          serverTime: Date.now(),
          pendingCommands: pending
        })
      };
    }

    return {
      statusCode: 405,
      headers: corsHeaders,
      body: JSON.stringify({ ok: false, message: "Method not allowed" })
    };
  } catch (err) {
    return {
      statusCode: 500,
      headers: corsHeaders,
      body: JSON.stringify({ ok: false, message: err.message || "Bridge server error" })
    };
  }
}
