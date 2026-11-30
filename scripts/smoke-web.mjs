import assert from "node:assert/strict";
import { createRequire } from "node:module";

const require = createRequire(process.env.TRAIL_SENSE_WEB_TEST_PACKAGE);
const { chromium } = require("playwright");
const url = process.argv[2];
const browser = await chromium.launch({
    executablePath: process.env.CHROME_BIN,
    args: ["--enable-unsafe-swiftshader"]
});

async function waitForApp(page) {
    await page.waitForSelector('body[aria-busy="false"]', { state: "attached", timeout: 60_000 });
}

// Use the worker already holding the app's OPFS locks, rather than an online fixture in another context.
function captureAppWorker() {
    const NativeWorker = window.Worker;
    window.Worker = class extends NativeWorker {
        postMessage(message, ...options) {
            if (message?.data?.cmd === "open" && message.data.fileName?.split("/").pop() === "trail-sense.db") {
                window.trailSenseTestWorker = this;
            }
            super.postMessage(message, ...options);
        }
    };
}

async function noteContents(page, seed) {
    return page.evaluate(async seed => {
        if (navigator.onLine) throw new Error("Persistence check must run offline");
        const worker = window.trailSenseTestWorker;
        if (!worker) throw new Error("Room did not open the app database");
        let nextId = -1;
        const request = (data) => new Promise((resolve, reject) => {
            const id = nextId--;
            const timeout = setTimeout(() => {
                worker.removeEventListener("message", onMessage, true);
                reject(new Error("No SQLite response for " + data.cmd));
            }, 10_000);
            function onMessage(event) {
                if (event.data.id !== id) return;
                // The driver owns the normal response handler; only consume this test's negative ID.
                event.stopImmediatePropagation();
                worker.removeEventListener("message", onMessage, true);
                clearTimeout(timeout);
                if (event.data.error) reject(new Error(event.data.error));
                else resolve(event.data.data);
            }
            worker.addEventListener("message", onMessage, true);
            worker.postMessage({ id, data });
        });
        const { databaseId } = await request({ cmd: "open", fileName: "trail-sense.db" });
        const execute = async (sql, bindings) => {
            const { statementId } = await request({ cmd: "prepare", databaseId, sql });
            try {
                return await request({ cmd: "step", statementId, bindings });
            } finally {
                worker.postMessage({ data: { cmd: "close", statementId } });
            }
        };
        const title = "Offline hiking smoke test";
        try {
            if (seed) {
                await execute("INSERT INTO notes (title, contents, created) VALUES (?, ?, ?)", [title, "Made it", 123]);
            }
            const { rows } = await execute("SELECT contents FROM notes WHERE title = ?", [title]);
            return rows;
        } finally {
            worker.postMessage({ data: { cmd: "close", databaseId } });
        }
    }, seed);
}

try {
    const context = await browser.newContext();
    await context.addInitScript(captureAppWorker);
    const page = await context.newPage();
    page.on("pageerror", error => console.error(error));
    await page.goto(url);
    await waitForApp(page);
    await page.waitForFunction(() => navigator.serviceWorker.controller !== null);
    await context.setOffline(true);
    await page.reload();
    await waitForApp(page);

    assert.deepEqual(await noteContents(page, true), [["Made it"]]);
    await page.reload();
    await waitForApp(page);
    assert.deepEqual(await noteContents(page, false), [["Made it"]]);
} finally {
    await browser.close();
}
