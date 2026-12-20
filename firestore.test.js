const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_123";
const BOB_UID = "bob_uid_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msAgo = 5000) {
  return new Date(Date.now() - msAgo);
}

function futureDate(msAhead = 60000) {
  return new Date(Date.now() + msAhead);
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated user cannot read or write any user path", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("watchlists").get());
  await assertFails(
    unauth.collection("users").doc(ALICE_UID).collection("watchlists").doc("wl_default").set({
      name: "Sneaky",
      createdAtMs: 1000,
      active: true,
      clientUpdatedAtMs: 1000,
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("drawings").get());
});

test("User profile enforces owner isolation, size bounds, and immutable fields", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(10000);

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Trader",
      email: "alice@example.com",
      photoUrl: "https://example.com/alice.png",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial update allowed
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).update({
      displayName: "Alice Updated",
      updatedAt: pastDate(1000),
    })
  );

  // Ghost field rejected
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: pastDate(500),
    })
  );

  // Immutable createdAt mutation rejected
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      createdAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );

  // Future timestamp rejected
  await assertFails(
    alice.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      createdAt: futureDate(),
      updatedAt: futureDate(),
    })
  );

  // Cross-user read & write rejected
  await assertFails(bob.collection("users").doc(ALICE_UID).get());
  await assertFails(bob.collection("users").doc(ALICE_UID).update({ displayName: "Hacked", updatedAt: pastDate(500) }));
});

test("Workspace preferences sync validates schema and rejects cross-user access", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(10000);

  const prefsPayload = {
    activeInstrumentKey: "binance:spot:BTCUSDT",
    secondaryInstrumentKey: "binance:spot:ETHUSDT",
    paneInstrumentKeys: ["binance:spot:BTCUSDT", "binance:spot:ETHUSDT", "binance:spot:SOLUSDT", "frankfurter:forex:EURUSD"],
    paneTimeframeIds: ["1h", "1h", "1h", "1h"],
    timeframeId: "1h",
    customTimeframeIds: ["45m", "3h", "1M"],
    pinnedTimeframeIds: ["15m", "1h", "4h", "1d"],
    favoriteTools: ["trendline", "hline", "fibret", "longpos"],
    chartTypeId: "candles",
    settings: {
      crosshairMode: "full",
      showGrid: true,
      themeMode: "dark",
      textScale: 1.0,
    },
    indicators: [{ id: "ind_1", type: "ema", visible: true }],
    indicatorDefaults: { ema: { id: "default_ema", type: "ema", visible: true } },
    drawingToolDefaults: { trendline: { id: "tpl_trendline", tool: "trendline" } },
    clientUpdatedAtMs: Date.now() - 5000,
    createdAt: created,
    updatedAt: created,
  };

  const prefsRef = alice.collection("users").doc(ALICE_UID).collection("workspace").doc("preferences");
  await assertSucceeds(prefsRef.set(prefsPayload));
  await assertSucceeds(prefsRef.get());
  await assertSucceeds(
    prefsRef.update({
      timeframeId: "4h",
      clientUpdatedAtMs: Date.now() - 1000,
      updatedAt: pastDate(1000),
    })
  );

  // Invalid docId rejected
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("workspace").doc("other").set(prefsPayload)
  );

  // Cross-user rejected
  await assertFails(
    bob.collection("users").doc(ALICE_UID).collection("workspace").doc("preferences").get()
  );
});

test("Watchlists and WatchlistItems enforce ID safety, bounds, and owner isolation", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(10000);

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("watchlists").doc("wl_default").set({
      name: "My Watchlist",
      createdAtMs: 1700000000000,
      active: true,
      clientUpdatedAtMs: 1700000000000,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Invalid ID containing colons rejected
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("watchlistItems").doc("wl_default__binance:spot:BTCUSDT").set({
      watchlistId: "wl_default",
      instrumentKey: "binance:spot:BTCUSDT",
      symbol: "BTCUSDT",
      nativeSymbol: "BTCUSDT",
      base: "BTC",
      quote: "USDT",
      name: "Bitcoin",
      sourceId: "binance",
      productId: "spot",
      categoryName: "CRYPTO",
      refPrice: 94250.5,
      decimals: 2,
      addedAt: 1700000000001,
      clientUpdatedAtMs: 1700000000001,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Safe hashed ID succeeds (optional quote & decimals omitted also succeeds)
  const itemRef = alice.collection("users").doc(ALICE_UID).collection("watchlistItems").doc("item_abc123def456");
  await assertSucceeds(
    itemRef.set({
      watchlistId: "wl_default",
      instrumentKey: "binance:spot:BTCUSDT",
      symbol: "BTCUSDT",
      nativeSymbol: "BTCUSDT",
      base: "BTC",
      name: "Bitcoin",
      sourceId: "binance",
      productId: "spot",
      categoryName: "CRYPTO",
      refPrice: 94250,
      addedAt: 1700000000001,
      clientUpdatedAtMs: 1700000000001,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reorder update succeeds
  await assertSucceeds(
    itemRef.update({
      addedAt: 1700000000999,
      clientUpdatedAtMs: 1700000000999,
      updatedAt: pastDate(1000),
    })
  );

  // List own items succeeds (even empty collection for Bob)
  await assertSucceeds(alice.collection("users").doc(ALICE_UID).collection("watchlistItems").get());
  await assertSucceeds(bob.collection("users").doc(BOB_UID).collection("watchlistItems").get());

  // Cross-user list & delete fail
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("watchlistItems").get());
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("watchlists").doc("wl_default").delete());
});

test("Alerts, AlertHistory, and Drawings validate payloads and enforce isolation", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(10000);

  const alertRef = alice.collection("users").doc(ALICE_UID).collection("alerts").doc("al_12345678");
  await assertSucceeds(
    alertRef.set({
      instrumentKey: "binance:spot:BTCUSDT",
      symbolLabel: "BTC/USDT",
      conditionId: "above",
      price: 95000.0,
      triggerModeId: "once",
      active: true,
      message: "Breakout level",
      decimals: 2,
      createdAtMs: 1700000000000,
      triggeredCount: 0,
      clientUpdatedAtMs: 1700000000000,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    alertRef.update({
      active: false,
      triggeredCount: 1,
      lastTriggeredAt: 1700000005000,
      lastEvaluatedPrice: 95120.5,
      clientUpdatedAtMs: 1700000005000,
      updatedAt: pastDate(1000),
    })
  );

  const histRef = alice.collection("users").doc(ALICE_UID).collection("alertHistory").doc("ah_87654321");
  await assertSucceeds(
    histRef.set({
      alertId: "al_12345678",
      instrumentKey: "binance:spot:BTCUSDT",
      symbolLabel: "BTC/USDT",
      conditionId: "above",
      targetPrice: 95000.0,
      hitPrice: 95120.5,
      message: "Breakout level",
      decimals: 2,
      triggeredAt: 1700000005000,
      createdAt: created,
    })
  );

  // Alert history is immutable (update denied)
  await assertFails(histRef.update({ hitPrice: 1.0 }));

  const drawingRef = alice.collection("users").doc(ALICE_UID).collection("drawings").doc("dr_abc123");
  await assertSucceeds(
    drawingRef.set({
      instrumentKey: "binance:spot:BTCUSDT",
      toolId: "longpos",
      colorHex: 0xff2962ff,
      strokeWidth: 1.5,
      lineStyleId: "solid",
      fillAlpha: 0.14,
      showLabels: true,
      customText: "",
      locked: false,
      extendLeft: false,
      extendRight: false,
      points: [
        { x: 10.5, p: 92000.0, t: 1700000000000 },
        { x: 25.0, p: 96000.0 },
      ],
      positionConfig: {
        showEntryLine: true,
        entryLineWidth: 1.0,
        alwaysShowDetails: false,
      },
      clientUpdatedAtMs: 1700000000000,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Invalid fillAlpha rejected
  await assertFails(drawingRef.update({ fillAlpha: 2.5, updatedAt: pastDate(1000) }));

  // Cross-user rejected
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("alerts").get());
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("drawings").get());
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("alertHistory").get());

  // Owner delete succeeds
  await assertSucceeds(drawingRef.delete());
  await assertSucceeds(alertRef.delete());
  await assertSucceeds(histRef.delete());
});

test("PineScripts enforce owner isolation, size bounds, and immutable createdAt", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(10000);

  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("pineScripts").get());

  const scriptRef = alice.collection("users").doc(ALICE_UID).collection("pineScripts").doc("ps_ema_cross_01");
  await assertSucceeds(
    scriptRef.set({
      name: "EMA Cross",
      code: "//@version=5\nindicator(\"EMA Cross\", overlay=true)\nplot(ta.ema(close, 9))",
      overlay: true,
      strategy: false,
      description: "Fast EMA overlay",
      clientUpdatedAtMs: 1700000000000,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Update succeeds preserving createdAt
  await assertSucceeds(
    scriptRef.update({
      name: "EMA Cross v2",
      clientUpdatedAtMs: 1700000005000,
      updatedAt: pastDate(1000),
    })
  );

  // Mutating createdAt denied
  await assertFails(
    scriptRef.update({
      createdAt: pastDate(1000),
      updatedAt: pastDate(500),
    })
  );

  // Oversized code rejected (> 25,000 chars)
  await assertFails(
    scriptRef.update({
      code: "x".repeat(25001),
      updatedAt: pastDate(500),
    })
  );

  // Ghost field rejected
  await assertFails(
    scriptRef.update({
      secretFlag: true,
      updatedAt: pastDate(500),
    })
  );

  // Cross-user read/list/write/delete denied
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("pineScripts").get());
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("pineScripts").doc("ps_ema_cross_01").get());
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("pineScripts").doc("ps_ema_cross_01").delete());

  // Owner list & delete succeed
  await assertSucceeds(alice.collection("users").doc(ALICE_UID).collection("pineScripts").get());
  await assertSucceeds(scriptRef.delete());
});
