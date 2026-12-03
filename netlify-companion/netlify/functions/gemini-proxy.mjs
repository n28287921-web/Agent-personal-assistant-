// Netlify Serverless Function: Secure Server-Side Gemini AI Proxy for Web Dashboard
// Set GEMINI_API_KEY in Netlify Site Settings -> Environment Variables.

const corsHeaders = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
  "Access-Control-Allow-Headers": "Content-Type, Authorization",
  "Content-Type": "application/json"
};

export async function handler(event) {
  if (event.httpMethod === "OPTIONS") {
    return { statusCode: 204, headers: corsHeaders, body: "" };
  }
  if (event.httpMethod !== "POST") {
    return { statusCode: 405, headers: corsHeaders, body: JSON.stringify({ error: "POST required" }) };
  }

  const apiKey = process.env.GEMINI_API_KEY;
  if (!apiKey) {
    return {
      statusCode: 500,
      headers: corsHeaders,
      body: JSON.stringify({ error: "GEMINI_API_KEY is not configured in Netlify environment variables." })
    };
  }

  try {
    const { prompt, language = "auto" } = JSON.parse(event.body || "{}");
    if (!prompt) {
      return { statusCode: 400, headers: corsHeaders, body: JSON.stringify({ error: "Missing prompt" }) };
    }

    const endpoint = `https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=${encodeURIComponent(apiKey)}`;
    const response = await fetch(endpoint, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        systemInstruction: {
          parts: [{
            text: `You are Aria, the bilingual Hindi + English companion assistant for AI Mobile Agent 2.0. Language preference: ${language}.`
          }]
        },
        contents: [{ role: "user", parts: [{ text: prompt }] }]
      })
    });

    const data = await response.json();
    const reply = data?.candidates?.[0]?.content?.parts?.[0]?.text || "No response from Gemini.";
    return {
      statusCode: response.ok ? 200 : response.status,
      headers: corsHeaders,
      body: JSON.stringify({ ok: response.ok, reply })
    };
  } catch (err) {
    return {
      statusCode: 500,
      headers: corsHeaders,
      body: JSON.stringify({ error: err.message || "Gemini proxy error" })
    };
  }
}
