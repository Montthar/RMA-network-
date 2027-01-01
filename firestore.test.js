const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const OWNER_UID = "owner_rma_president";
const OWNER_EMAIL = "nkn661646@gmail.com";
const ALICE_UID = "alice_host_1";
const BOB_UID = "bob_host_2";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

function ownerCtx() {
  return testEnv
    .authenticatedContext(OWNER_UID, { email: OWNER_EMAIL, email_verified: true })
    .firestore();
}

function unverifiedOwnerCtx() {
  return testEnv
    .authenticatedContext("spoof_uid", { email: OWNER_EMAIL, email_verified: false })
    .firestore();
}

function userCtx(uid, email = `${uid}@example.com`) {
  return testEnv
    .authenticatedContext(uid, { email, email_verified: true })
    .firestore();
}

function validServerPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 1000);
  return {
    userId: uid,
    name: "RMA-Survival",
    gameMode: "SURVIVAL",
    edition: "CROSSPLAY",
    mcVersion: "1.21.4",
    software: "PURPUR",
    ramMb: 4096,
    cpuCores: 2,
    storageGb: 30,
    port: 25565,
    hostAddress: "play.rma-network.local",
    status: "STOPPED",
    autoStartEnabled: true,
    autoStartTime: "14:00",
    autoStopEnabled: true,
    autoStopTime: "02:00",
    plugins: ["LuckPerms", "Geyser", "Floodgate"],
    backupCount: 0,
    lastConsoleLine: "[RMA Engine] Ready.",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validNodePayload(uid, ownerUsername, overrides = {}) {
  const now = new Date(Date.now() - 1000);
  return {
    userId: uid,
    nodeName: "Node-Home-PC",
    ownerUsername,
    platform: "LINUX_VPS",
    ramTotalGb: 16,
    ramSharedGb: 8,
    cpuTotalCores: 8,
    cpuSharedCores: 4,
    storageSharedGb: 80,
    sharingEnabled: true,
    consentAccepted: true,
    healthStatus: "ONLINE",
    failoverPriority: 1,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

test("Unauthenticated users are denied across shared collections", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("rmaServers").get());
  await assertFails(unauth.collection("rmaNodes").get());
  await assertFails(unauth.collection("rmaMembers").doc(ALICE_UID).get());
  await assertFails(unauth.collection("rmaAuditLogs").get());
});

test("Only verified nkn661646@gmail.com holds Super Owner powers (unverified blocked)", async () => {
  const owner = ownerCtx();
  const spoof = unverifiedOwnerCtx();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    owner.collection("rmaMembers").doc(OWNER_UID).set({
      userId: OWNER_UID,
      username: "RMA-President",
      usernameLower: "rma-president",
      role: "OWNER",
      permissions: ["START_SERVER", "HOST_NODE", "FULL_ADMIN"],
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(owner.collection("rmaServers").doc("srv1").set(validServerPayload(OWNER_UID)));

  // Unverified spoof claiming same email MUST fail
  await assertFails(spoof.collection("rmaServers").doc("srv_spoof").set(validServerPayload("spoof_uid")));
  await assertFails(spoof.collection("rmaMembers").get());
});

test("Regular users can set username, cannot self-promote, can START server & host OWN node", async () => {
  const owner = ownerCtx();
  const alice = userCtx(ALICE_UID);
  const bob = userCtx(BOB_UID);
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(owner.collection("rmaServers").doc("srv1").set(validServerPayload(OWNER_UID)));

  // Alice cannot self-promote to OWNER or add FULL_ADMIN
  await assertFails(
    alice.collection("rmaMembers").doc(ALICE_UID).set({
      userId: ALICE_UID,
      username: "Alice",
      usernameLower: "alice",
      role: "OWNER",
      permissions: ["START_SERVER", "HOST_NODE", "FULL_ADMIN"],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Alice registers normally as HOST_PLAYER
  await assertSucceeds(
    alice.collection("rmaMembers").doc(ALICE_UID).set({
      userId: ALICE_UID,
      username: "AlicePro",
      usernameLower: "alicepro",
      role: "HOST_PLAYER",
      permissions: ["START_SERVER", "HOST_NODE"],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Alice can edit her own username, cannot change permissions or list members
  await assertSucceeds(
    alice.collection("rmaMembers").doc(ALICE_UID).update({
      username: "AliceMC",
      usernameLower: "alicemc",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    alice.collection("rmaMembers").doc(ALICE_UID).update({
      permissions: ["START_SERVER", "HOST_NODE", "STOP_SERVER"],
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(alice.collection("rmaMembers").get());

  // Alice CAN START a stopped server
  await assertSucceeds(
    alice.collection("rmaServers").doc("srv1").update({
      status: "RUNNING",
      lastConsoleLine: "[AliceMC] START",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Alice CANNOT stop, replace bundle, or delete the server
  await assertFails(
    alice.collection("rmaServers").doc("srv1").update({
      status: "STOPPED",
      lastConsoleLine: "[AliceMC] STOP",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    alice.collection("rmaServers").doc("srv1").update({
      name: "HackedBundle",
      gameMode: "PVP",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(alice.collection("rmaServers").doc("srv1").delete());

  // Alice CAN volunteer her OWN hosting node with explicit consent
  await assertSucceeds(alice.collection("rmaNodes").doc("n_alice").set(validNodePayload(ALICE_UID, "AliceMC")));
  // Without consent MUST fail
  await assertFails(
    alice.collection("rmaNodes").doc("n_bad").set(validNodePayload(ALICE_UID, "AliceMC", { consentAccepted: false }))
  );
  // Bob CANNOT delete or tamper with Alice's node
  await assertFails(
    bob.collection("rmaNodes").doc("n_alice").update({
      healthStatus: "OFFLINE",
      sharingEnabled: false,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(bob.collection("rmaNodes").doc("n_alice").delete());
});

test("Owner can grant STOP_SERVER by username doc and replace server bundle; delegated user still blocked from Owner actions", async () => {
  const owner = ownerCtx();
  const alice = userCtx(ALICE_UID);
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(owner.collection("rmaServers").doc("srv1").set(validServerPayload(OWNER_UID, { status: "RUNNING" })));
  await assertSucceeds(
    alice.collection("rmaMembers").doc(ALICE_UID).set({
      userId: ALICE_UID,
      username: "AliceStaff",
      usernameLower: "alicestaff",
      role: "HOST_PLAYER",
      permissions: ["START_SERVER", "HOST_NODE"],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Owner lists members and grants ONLY STOP_SERVER to Alice
  await assertSucceeds(owner.collection("rmaMembers").get());
  await assertSucceeds(
    owner.collection("rmaMembers").doc(ALICE_UID).update({
      role: "DELEGATED",
      permissions: ["START_SERVER", "HOST_NODE", "STOP_SERVER"],
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Now Alice CAN stop the server
  await assertSucceeds(
    alice.collection("rmaServers").doc("srv1").update({
      status: "STOPPED",
      lastConsoleLine: "[AliceStaff] STOP",
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Alice still CANNOT delete or replace server bundle or read audit logs
  await assertFails(alice.collection("rmaServers").doc("srv1").delete());
  await assertFails(
    alice.collection("rmaServers").doc("srv1").update({
      name: "NewPack",
      software: "PAPER",
      updatedAt: new Date(Date.now() - 300),
    })
  );
  await assertFails(alice.collection("rmaAuditLogs").get());

  // Owner CAN replace server bundle completely
  await assertSucceeds(
    owner.collection("rmaServers").doc("srv1").update({
      name: "RMA-Crystal-V2",
      gameMode: "CRYSTAL_BOX",
      software: "PURPUR",
      ramMb: 8192,
      cpuCores: 4,
      plugins: ["LuckPerms", "Geyser", "Floodgate", "WorldGuard"],
      status: "STOPPED",
      backupCount: 0,
      lastConsoleLine: "[RMA Engine] Bundle replaced.",
      updatedAt: new Date(Date.now() - 200),
    })
  );
});

test("Audit logs are append-only; only Owner or VIEW_AUDIT can read", async () => {
  const owner = ownerCtx();
  const alice = userCtx(ALICE_UID);
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    alice.collection("rmaAuditLogs").doc("log1").set({
      userId: ALICE_UID,
      actorName: "AliceMC",
      category: "SERVER",
      title: "START: RMA-Survival",
      detail: "Started by member",
      severity: "INFO",
      createdAt: now,
    })
  );
  await assertFails(alice.collection("rmaAuditLogs").doc("log1").update({ title: "Tampered" }));
  await assertFails(owner.collection("rmaAuditLogs").doc("log1").update({ title: "Tampered" }));
  await assertFails(alice.collection("rmaAuditLogs").get());
  await assertSucceeds(owner.collection("rmaAuditLogs").get());
});

test("HostingServer validates Java/Bedrock IPs, Bedrock port range, and all-version flag", async () => {
  const owner = ownerCtx();
  await assertSucceeds(
    owner.collection("rmaServers").doc("srv_crossplay").set(
      validServerPayload(OWNER_UID, {
        hostAddress: "play.rma.gg",
        bedrockAddress: "be.rma.gg",
        bedrockPort: 19132,
        supportAllVersions: true,
        plugins: ["ViaVersion", "ViaBackwards", "ViaRewind", "Geyser", "Floodgate"],
      })
    )
  );
  // Invalid Bedrock port below 1024 must be rejected
  await assertFails(
    owner.collection("rmaServers").doc("srv_bad_be_port").set(
      validServerPayload(OWNER_UID, {
        bedrockAddress: "be.rma.gg",
        bedrockPort: 80,
      })
    )
  );
  // Invalid non-boolean supportAllVersions must be rejected
  await assertFails(
    owner.collection("rmaServers").doc("srv_bad_ver_flag").set(
      validServerPayload(OWNER_UID, {
        supportAllVersions: "yes",
      })
    )
  );
  // Valid 100,000-player multi-proxy cluster target succeeds
  await assertSucceeds(
    owner.collection("rmaServers").doc("srv_100k").set(
      validServerPayload(OWNER_UID, {
        maxPlayers: 100000,
        plugins: ["spark", "Chunky", "ViaVersion", "ViaBackwards", "ViaRewind", "Geyser", "Floodgate"],
      })
    )
  );
  // Excessive maxPlayers > 100000 must be rejected
  await assertFails(
    owner.collection("rmaServers").doc("srv_bad_max").set(
      validServerPayload(OWNER_UID, {
        maxPlayers: 100001,
      })
    )
  );
});

test("rmaServerProps validates map URLs and RBAC; rmaPlayers restricts writes", async () => {
  const owner = ownerCtx();
  const alice = userCtx(ALICE_UID);
  const now = new Date(Date.now() - 1000);

  const validProps = {
    serverId: "srv1",
    userId: OWNER_UID,
    difficulty: "normal",
    gamemode: "survival",
    pvp: true,
    keepInventory: true,
    petRetention: true,
    allowFlight: false,
    whitelist: false,
    hardcore: false,
    spawnProtection: 16,
    viewDistance: 8,
    simulationDistance: 6,
    motd: "RMA NETWORK",
    worldMapUrl: "https://map.rma.gg",
    updatedAt: now,
  };

  await assertSucceeds(owner.collection("rmaServerProps").doc("srv1").set(validProps));
  await assertSucceeds(alice.collection("rmaServerProps").doc("srv1").get());
  await assertFails(alice.collection("rmaServerProps").doc("srv1").set({ ...validProps, userId: ALICE_UID }));
  await assertFails(owner.collection("rmaServerProps").doc("srv1").set({ ...validProps, worldMapUrl: "javascript:alert(1)" }));

  const validPlayer = {
    userId: OWNER_UID,
    playerName: "SteveRMA",
    platform: "JAVA",
    serverName: "RMA-Lobby",
    rankLabel: "MEMBER",
    status: "ONLINE",
    worldName: "world",
    coordsText: "10, 64, -20",
    inventorySummary: "Diamond Sword, Shield",
    createdAt: now,
    updatedAt: now,
  };

  await assertSucceeds(owner.collection("rmaPlayers").doc("p1").set(validPlayer));
  await assertSucceeds(alice.collection("rmaPlayers").doc("p1").get());
  await assertFails(alice.collection("rmaPlayers").doc("p2").set({ ...validPlayer, userId: ALICE_UID }));
  await assertFails(alice.collection("rmaPlayers").doc("p1").delete());
});
