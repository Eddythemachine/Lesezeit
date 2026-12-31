const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: { rules, host: emulatorHost, port: emulatorPort },
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users cannot read or write any Lesezeit collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const ts = new Date(Date.now() - 2000);
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("books").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("vocabulary").doc("w1").set({
      germanWord: "das Buch",
      englishMeaning: "the book",
      exampleSentence: "Ich lese das Buch.",
      bookTitle: "Probe",
      personalNote: "",
      reviewStatus: "NEW",
      nextReviewDate: 0,
      intervalDays: 0,
      easeFactor: 2.5,
      repetitionCount: 0,
      dateAdded: Date.now(),
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("Owner can create, read, update, and list book metadata and vocabulary; cross-user blocked", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      germanLevel: "B1",
      readerTheme: "LIGHT",
      fontSize: 19,
      lineSpacing: 1.55,
      paragraphSpacing: 14,
      ttsSpeed: 1.0,
      continuousReading: true,
      sentenceHighlighting: true,
      dailyReadingGoalMinutes: 20,
      dailyVocabularyGoal: 10,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("books").doc("book_1").set({
      title: "Der Froschkönig",
      author: "Brüder Grimm",
      fileType: "TXT",
      totalWords: 1200,
      totalChapters: 3,
      currentChapter: 0,
      currentPosition: 0,
      progressPercentage: 12.5,
      dateImported: Date.now() - 10000,
      lastReadAt: Date.now(),
      completed: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("books").doc("book_1").update({
      progressPercentage: 25.0,
      currentChapter: 1,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("books").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("books").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("books").doc("book_1").get());
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("books").doc("book_1").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("books").doc("book_2").set({
      id: "book_2",
      title: "Extra ID blocked",
      author: "",
      fileType: "EPUB",
      totalWords: 10,
      totalChapters: 1,
      currentChapter: 0,
      currentPosition: 0,
      progressPercentage: 0,
      dateImported: 1,
      lastReadAt: 1,
      completed: false,
      createdAt: created,
      updatedAt: created,
    })
  );
});
