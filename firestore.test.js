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

// 1. Unauthenticated users cannot read or write
test("Unauthenticated user: cannot read users", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").get());
});

test("Unauthenticated user: cannot read posts", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("posts").get());
});

test("Unauthenticated user: cannot create user document", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(
    unauthDb.collection("users").doc("test").set({
      id: "test",
      name: "Test",
      username: "test",
      fansCount: 0,
      friendsCount: 0,
      postsCount: 0,
      vipStarActive: false
    })
  );
});

// 2. Authenticated user operations & isolation
test("Authenticated user: can create own profile", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      id: ALICE_UID,
      name: "Alice Developer",
      username: "alice_dev",
      fansCount: 0,
      friendsCount: 0,
      postsCount: 0,
      vipStarActive: true
    })
  );
});

test("Cross-user isolation: Bob cannot overwrite Alice profile", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await aliceDb.collection("users").doc(ALICE_UID).set({
    id: ALICE_UID,
    name: "Alice Developer",
    username: "alice_dev",
    fansCount: 0,
    friendsCount: 0,
    postsCount: 0,
    vipStarActive: true
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      name: "Hacked by Bob"
    })
  );
});

test("Private user data: Bob cannot read Alice private data", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await aliceDb.collection("users").doc(ALICE_UID).collection("userData").doc("settings").set({
    theme: "dark",
    streakTokens: 5
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("userData").doc("settings").get()
  );
});

test("Drafts: Bob cannot read or write Alice drafts", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("drafts").doc("draft_1").set({
      id: "draft_1",
      authorId: ALICE_UID,
      type: "PHOTO",
      caption: "Alice secret draft"
    })
  );

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("drafts").doc("draft_1").get()
  );
});

test("Posts: Alice can create post, Bob cannot delete Alice post", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(
    aliceDb.collection("posts").doc("post_1").set({
      id: "post_1",
      authorId: ALICE_UID,
      authorName: "Alice",
      authorUsername: "alice_dev",
      caption: "Hello AKASH SOCIAL!",
      type: "PHOTO",
      likesCount: 0,
      commentsCount: 0
    })
  );

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(
    bobDb.collection("posts").doc("post_1").delete()
  );
});
