const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_rabbani_123";
const BOB_UID = "bob_other_456";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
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
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

function pastDate(offsetMs = 5000) {
  return new Date(Date.now() - offsetMs);
}

test("Unauthenticated user: denied across all user collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("products").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("knowledge").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("pronunciations").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("unansweredQueries").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("settings").doc("voice").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("products").doc("prod_1").set({
      userId: ALICE_UID,
      name: "Test",
      genericName: "",
      category: "কীটনাশক",
      sizes: [],
      usageInstructions: "",
      targetPests: "",
      description: "",
      barcode: "",
      imageData: "",
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
});

test("Cross-user isolation: Bob cannot read, list, create, update, or delete Alice's data", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await db.collection("users").doc(ALICE_UID).collection("products").doc("prod_1").set({
      userId: ALICE_UID,
      name: "এমিস্টার টপ ৩২৫ এসসি",
      genericName: "Azoxystrobin",
      category: "ছত্রাকনাশক",
      sizes: [{ sizeLabel: "১০০ মিলি", price: 450.0, stockCount: 20 }],
      usageInstructions: "প্রতি লিটারে ১ মিলি",
      targetPests: "ব্লাস্ট",
      description: "ভালো ছত্রাকনাশক",
      barcode: "890123456001",
      imageData: "",
      createdAt: pastDate(10000),
      updatedAt: pastDate(10000),
    });
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("products").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("products").doc("prod_1").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("products").doc("prod_1").update({
      name: "Hacked",
      updatedAt: pastDate(),
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("products").doc("prod_1").delete());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("knowledge").doc("k_1").set({
      userId: BOB_UID,
      topic: "Spoof",
      question: "",
      answer: "Spoof",
      crop: "",
      pestOrDisease: "",
      keywords: [],
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
});

test("Owner Products: create, list, partial update, delete succeed; invalid payloads fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const col = aliceDb.collection("users").doc(ALICE_UID).collection("products");
  const created = pastDate(10000);

  await assertSucceeds(
    col.doc("preset_prod_1").set({
      userId: ALICE_UID,
      name: "এমিস্টার টপ ৩২৫ এসসি",
      genericName: "Azoxystrobin",
      category: "ছত্রাকনাশক",
      sizes: [{ sizeLabel: "১০০ মিলি", price: 450.0, stockCount: 50 }],
      usageInstructions: "প্রতি লিটার পানিতে ১ মিলি",
      targetPests: "ব্লাস্ট",
      description: "বিবরণ",
      barcode: "890123456001",
      imageData: "",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(col.get());

  await assertSucceeds(
    col.doc("preset_prod_1").update({
      name: "এমিস্টার টপ ৩২৫ এসসি (আপডেট)",
      sizes: [{ sizeLabel: "১০০ মিলি", price: 460.0, stockCount: 45 }],
      updatedAt: pastDate(1000),
    })
  );

  // Reject ghost field / @DocumentId 'id' leakage
  await assertFails(
    col.doc("prod_2").set({
      id: "prod_2",
      userId: ALICE_UID,
      name: "Invalid",
      genericName: "",
      category: "কীটনাশক",
      sizes: [],
      usageInstructions: "",
      targetPests: "",
      description: "",
      barcode: "",
      imageData: "",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    col.doc("preset_prod_1").update({
      createdAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );

  // Reject future timestamp
  await assertFails(
    col.doc("prod_future").set({
      userId: ALICE_UID,
      name: "Future",
      genericName: "",
      category: "কীটনাশক",
      sizes: [],
      usageInstructions: "",
      targetPests: "",
      description: "",
      barcode: "",
      imageData: "",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Reject oversized name
  await assertFails(
    col.doc("prod_big").set({
      userId: ALICE_UID,
      name: "a".repeat(250),
      genericName: "",
      category: "কীটনাশক",
      sizes: [],
      usageInstructions: "",
      targetPests: "",
      description: "",
      barcode: "",
      imageData: "",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(col.doc("preset_prod_1").delete());
});

test("Owner Knowledge, Pronunciations, UnansweredQueries, and VoiceSettings CRUD succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const userDoc = aliceDb.collection("users").doc(ALICE_UID);
  const created = pastDate(10000);

  // KnowledgeEntry
  await assertSucceeds(
    userDoc.collection("knowledge").doc("know_1").set({
      userId: ALICE_UID,
      topic: "ধানের ব্লাস্ট",
      question: "লক্ষণ কী?",
      answer: "এমিস্টার টপ স্প্রে করুন।",
      crop: "ধান",
      pestOrDisease: "ব্লাস্ট",
      keywords: ["ব্লাস্ট", "ধান"],
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(userDoc.collection("knowledge").get());
  await assertSucceeds(
    userDoc.collection("knowledge").doc("know_1").update({
      answer: "নতুন পরামর্শ",
      updatedAt: pastDate(1000),
    })
  );

  // PronunciationCorrection (autoGenerated instead of isAutoGenerated)
  await assertSucceeds(
    userDoc.collection("pronunciations").doc("pron_1").set({
      userId: ALICE_UID,
      misheardWord: "এমিস্টর",
      correctProductName: "এমিস্টার টপ ৩২৫ এসসি",
      notes: "উচ্চারণ",
      autoGenerated: false,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(userDoc.collection("pronunciations").get());

  // UnansweredQuery
  await assertSucceeds(
    userDoc.collection("unansweredQueries").doc("uq_1").set({
      userId: ALICE_UID,
      queryText: "টমেটোর পাতা কুঁকড়ে যাচ্ছে",
      askCount: 2,
      lastAskedAtMs: Date.now() - 2000,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    userDoc.collection("unansweredQueries").doc("uq_1").update({
      askCount: 3,
      lastAskedAtMs: Date.now() - 500,
      updatedAt: pastDate(500),
    })
  );

  // VoiceSettings
  await assertSucceeds(
    userDoc.collection("settings").doc("voice").set({
      userId: ALICE_UID,
      personaId: "bengali_gentle_advisor",
      speechRate: 0.95,
      pitch: 1.0,
      ttsEnabled: true,
      continuousVoiceMode: true,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    userDoc.collection("settings").doc("voice").update({
      speechRate: 1.05,
      ttsEnabled: false,
      updatedAt: pastDate(500),
    })
  );
});
