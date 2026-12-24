const SYMBOLS = [
    { code: "RELIANCE",  color: "#fbbf24" },
    { code: "TCS",       color: "#60a5fa" },
    { code: "INFY",      color: "#34d399" },
    { code: "HDFCBANK",  color: "#f472b6" },
    { code: "ICICIBANK", color: "#a78bfa" }
];

const subscribed = new Set(["RELIANCE", "TCS"]);
const latestTicks = {};
const priceHistory = {};
let localTickCount = 0;
let socket = null;

const statusDot = document.getElementById("statusDot");
const statusText = document.getElementById("statusText");
const symbolToggles = document.getElementById("symbolToggles");
const tableBody = document.getElementById("marketTableBody");
const eventLog = document.getElementById("eventLog");
const tickCounter = document.getElementById("tickCounter");
const tickerTrack = document.getElementById("tickerTrack");

function buildSparkline(prices, isUp) {
    if (!prices || prices.length < 2) {
        return `<span class="muted" style="font-size:11px;">—</span>`;
    }
    const w = 92;
    const h = 24;
    const min = Math.min(...prices);
    const max = Math.max(...prices);
    const span = max - min || 1;

    const points = prices.map((p, i) => {
        const x = (i / (prices.length - 1)) * (w - 4) + 2;
        const y = h - 3 - ((p - min) / span) * (h - 6);
        return `${x.toFixed(1)},${y.toFixed(1)}`;
    }).join(" ");

    const stroke = isUp ? "#047857" : "#be123c";
    return `
        <svg width="${w}" height="${h}" viewBox="0 0 ${w} ${h}" aria-hidden="true">
            <polyline fill="none" stroke="${stroke}" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" points="${points}" />
        </svg>
    `;
}

function updateTickerTape() {
    const active = SYMBOLS.filter(s => latestTicks[s.code]);
    if (active.length === 0) return;

    const markup = active.map(s => {
        const t = latestTicks[s.code];
        const sign = t.change >= 0 ? "+" : "";
        const cls = t.change >= 0 ? "tape-up" : "tape-down";
        return `<span class="tape-item"><strong>${t.symbol}</strong> ₹${Number(t.price).toFixed(2)} <span class="${cls}">${sign}${Number(t.change).toFixed(2)}</span></span>`;
    }).join("");

    tickerTrack.innerHTML = markup + markup + markup;
}

function renderToggles() {
    symbolToggles.innerHTML = "";
    SYMBOLS.forEach(({ code, color }) => {
        const btn = document.createElement("button");
        btn.type = "button";
        btn.className = "toggle-btn" + (subscribed.has(code) ? " active" : "");
        btn.innerHTML = `<span class="sym-dot" style="background:${color};margin-right:0;"></span>${code}`;
        btn.addEventListener("click", () => toggleSymbol(code));
        symbolToggles.appendChild(btn);
    });
}

function renderTable() {
    tableBody.innerHTML = "";
    if (subscribed.size === 0) {
        const tr = document.createElement("tr");
        tr.innerHTML = `<td colspan="6" class="muted" style="text-align:center;padding:36px;">No symbols selected. Toggle a stock above to subscribe.</td>`;
        tableBody.appendChild(tr);
        return;
    }

    SYMBOLS.filter(s => subscribed.has(s.code)).forEach(({ code, color }) => {
        const tick = latestTicks[code];
        const tr = document.createElement("tr");
        tr.id = `row-${code}`;

        if (!tick) {
            tr.innerHTML = `
                <td class="symbol-cell"><span class="sym-dot" style="background:${color};"></span>${code}</td>
                <td><span class="muted">—</span></td>
                <td class="num muted">—</td>
                <td class="num muted">—</td>
                <td class="num muted">—</td>
                <td class="num muted">—</td>
            `;
        } else {
            const isUp = tick.change >= 0;
            const cls = isUp ? "up" : "down";
            const sign = isUp ? "+" : "";
            const spark = buildSparkline(priceHistory[code], isUp);
            tr.innerHTML = `
                <td class="symbol-cell"><span class="sym-dot" style="background:${color};"></span>${tick.symbol}</td>
                <td>${spark}</td>
                <td class="num">${Number(tick.price).toFixed(2)}</td>
                <td class="num"><span class="change-pill ${cls}">${sign}${Number(tick.change).toFixed(2)}</span></td>
                <td class="num">${tick.volume}</td>
                <td class="num muted">${tick.timestamp}</td>
            `;
        }
        tableBody.appendChild(tr);
    });
}

function flashRow(symbol, isUp) {
    const row = document.getElementById(`row-${symbol}`);
    if (!row) return;
    const cls = isUp ? "flash-up" : "flash-down";
    row.classList.remove("flash-up", "flash-down");
    void row.offsetWidth;
    row.classList.add(cls);
    setTimeout(() => row.classList.remove(cls), 500);
}

function addLog(text, isError = false) {
    const li = document.createElement("li");
    if (isError) li.classList.add("err");
    li.textContent = text;
    eventLog.prepend(li);
    while (eventLog.children.length > 20) {
        eventLog.removeChild(eventLog.lastChild);
    }
}

function sendAction(action, symbols) {
    if (!socket || socket.readyState !== WebSocket.OPEN) {
        addLog(`Cannot send ${action}: socket disconnected`, true);
        return;
    }
    socket.send(JSON.stringify({ action, symbols }));
}

function toggleSymbol(symbol) {
    if (subscribed.has(symbol)) {
        subscribed.delete(symbol);
        sendAction("UNSUBSCRIBE", [symbol]);
    } else {
        subscribed.add(symbol);
        sendAction("SUBSCRIBE", [symbol]);
    }
    renderToggles();
    renderTable();
}

function connectWebSocket() {
    const protocol = location.protocol === "https:" ? "wss" : "ws";
    socket = new WebSocket(`${protocol}://${location.host}/market`);

    socket.addEventListener("open", () => {
        statusDot.className = "dot online";
        statusText.textContent = "Connected";
        addLog("Connected to /market");
        if (subscribed.size > 0) {
            sendAction("SUBSCRIBE", Array.from(subscribed));
        }
    });

    socket.addEventListener("message", event => {
        const data = JSON.parse(event.data);

        if (data.status === "SUBSCRIBED" || data.status === "UNSUBSCRIBED") {
            addLog(`${data.status}: ${data.symbols.join(", ")}`);
            return;
        }
        if (data.status === "ERROR") {
            addLog(`ERROR: ${data.message}`, true);
            return;
        }
        if (data.symbol) {
            latestTicks[data.symbol] = data;
            if (!priceHistory[data.symbol]) priceHistory[data.symbol] = [];
            priceHistory[data.symbol].push(Number(data.price));
            if (priceHistory[data.symbol].length > 16) priceHistory[data.symbol].shift();

            localTickCount++;
            tickCounter.textContent = `${localTickCount} ticks`;
            renderTable();
            updateTickerTape();
            flashRow(data.symbol, data.change >= 0);
            addLog(`${data.symbol}  ₹${Number(data.price).toFixed(2)}  (${data.change >= 0 ? "+" : ""}${data.change})  vol ${data.volume}`);
        }
    });

    socket.addEventListener("close", () => {
        statusDot.className = "dot offline";
        statusText.textContent = "Disconnected";
        addLog("Connection closed. Retrying in 3s…", true);
        setTimeout(connectWebSocket, 3000);
    });
}

async function pollMetrics() {
    try {
        const res = await fetch("/api/metrics");
        if (!res.ok) return;
        const m = await res.json();
        document.getElementById("metricSessions").textContent = m.activeSessions;
        document.getElementById("metricSymbols").textContent = m.activeSubscribedSymbols;
        document.getElementById("metricTicks").textContent = m.totalTicksBroadcast;
        document.getElementById("metricUptime").textContent = `${m.uptimeSeconds}s`;
    } catch {
        // server temporarily unreachable
    }
}

document.getElementById("clearLogBtn").addEventListener("click", () => {
    eventLog.innerHTML = "";
});

renderToggles();
renderTable();
connectWebSocket();
pollMetrics();
setInterval(pollMetrics, 2000);