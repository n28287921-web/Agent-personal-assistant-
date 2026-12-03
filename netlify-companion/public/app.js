const bridgeEndpoint = "/.netlify/functions/agent-bridge";
const geminiEndpoint = "/.netlify/functions/gemini-proxy";

const deviceSummaryEl = document.getElementById("deviceSummary");
const permissionGridEl = document.getElementById("permissionGrid");
const commandListEl = document.getElementById("commandList");
const notifListEl = document.getElementById("notifList");
const bridgeStatusEl = document.getElementById("bridgeStatus");
const commandFeedbackEl = document.getElementById("commandFeedback");
const tokenInputEl = document.getElementById("bridgeTokenInput");

function authHeaders() {
  const token = tokenInputEl.value.trim();
  const headers = { "Content-Type": "application/json" };
  if (token) headers["Authorization"] = `Bearer ${token}`;
  return headers;
}

async function refreshState() {
  try {
    const res = await fetch(bridgeEndpoint, { headers: authHeaders() });
    if (!res.ok) {
      bridgeStatusEl.textContent = `Auth / HTTP ${res.status}`;
      return;
    }
    const data = await res.json();
    bridgeStatusEl.textContent = "HTTPS Connected";

    const d = data.device;
    if (d) {
      deviceSummaryEl.innerHTML = `
        <strong>${d.deviceModel || "Android"}</strong> (Android ${d.androidVersion || "?"}) •
        Pkg: <code>${d.packageName}</code> •
        Active Tasks: <strong>${d.activeTaskCount || 0}</strong> •
        Foreground: <code>${d.activeForegroundApp || "N/A"}</code>
      `;
      const perms = d.permissions || {};
      permissionGridEl.innerHTML = Object.entries(perms)
        .map(([k, v]) => `<div class="perm-badge"><span>${k}</span><span class="${v ? "on" : "off"}">${v ? "ON" : "OFF"}</span></div>`)
        .join("");

      const notifs = d.recentNotifications || [];
      notifListEl.innerHTML = notifs.length
        ? notifs.map((n) => `<li><strong>${n.appLabel}: ${n.title}</strong><br/><span class="muted">${n.text}</span></li>`).join("")
        : `<li class="muted">No captured notifications synced yet.</li>`;
    }

    const cmds = data.commands || [];
    commandListEl.innerHTML = cmds.length
      ? cmds.map((c) => `<li><code>[${c.status}]</code> ${c.commandText}</li>`).join("")
      : `<li class="muted">No queued commands.</li>`;
  } catch (err) {
    bridgeStatusEl.textContent = "Offline";
  }
}

document.getElementById("commandForm").addEventListener("submit", async (e) => {
  e.preventDefault();
  const text = document.getElementById("commandInput").value.trim();
  if (!text) return;
  const res = await fetch(`${bridgeEndpoint}?action=queue`, {
    method: "POST",
    headers: authHeaders(),
    body: JSON.stringify({ commandText: text })
  });
  const data = await res.json();
  commandFeedbackEl.textContent = data.message || "Queued.";
  document.getElementById("commandInput").value = "";
  refreshState();
});

document.getElementById("aiForm").addEventListener("submit", async (e) => {
  e.preventDefault();
  const prompt = document.getElementById("aiPrompt").value.trim();
  if (!prompt) return;
  const replyBox = document.getElementById("aiReply");
  replyBox.textContent = "Thinking...";
  const res = await fetch(geminiEndpoint, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ prompt })
  });
  const data = await res.json();
  replyBox.textContent = data.reply || data.error || "Error";
});

refreshState();
setInterval(refreshState, 6000);
