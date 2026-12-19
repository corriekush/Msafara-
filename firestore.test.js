const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_host_123";
const BOB_UID = "bob_traveler_456";
const CAROL_UID = "carol_other_789";

const SAMPLE_B64 = "A".repeat(120);

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validMemberProfile(uid, overrides = {}) {
  const ts = new Date(Date.now() - 5000);
  return {
    uid,
    fullName: "Bob Kamau",
    phone: "0722000111",
    photoType: "Passport / Headshot",
    profilePhotoBase64: SAMPLE_B64,
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function validPublicProfile(overrides = {}) {
  const ts = new Date(Date.now() - 5000);
  return {
    displayName: "Alice Wanjiku",
    photoType: "Full Body",
    avatarBase64: SAMPLE_B64,
    hostVerificationState: "NONE",
    updatedAt: ts,
    ...overrides,
  };
}

function validHostVerification(uid, overrides = {}) {
  const ts = new Date(Date.now() - 5000);
  return {
    uid,
    legalName: "Alice Wanjiku Mwangi",
    idType: "National ID",
    idNumber: "31245678",
    phone: "0712345678",
    emergencyContactName: "Peter Mwangi",
    emergencyContactPhone: "0700111222",
    vehiclePlate: "KDA 456B",
    idFrontBase64: SAMPLE_B64,
    idBackBase64: SAMPLE_B64,
    passportPhotoBase64: SAMPLE_B64,
    status: "PENDING_REVIEW",
    consentAccepted: true,
    submittedAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function validTripPayload(overrides = {}) {
  const ts = new Date(Date.now() - 5000);
  return {
    hostId: ALICE_UID,
    hostName: "Alice Wanjiku",
    title: "Maasai Mara 4x4 Overland",
    region: "Kenya",
    style: "4x4 Overland",
    origin: "Nairobi",
    destination: "Maasai Mara",
    pickupPoint: "Java House Waiyaki Way",
    departureDate: "2027-02-14",
    durationDays: 3,
    vehicleType: "4x4 Land Cruiser",
    totalSeats: 6,
    seatsBooked: 0,
    priceKes: 14500,
    coverKey: "maasai_mara",
    description: "Three-day group overland convoy through Narok into the Mara reserve.",
    included: ["Fuel", "Park Fees", "Guide"],
    status: "OPEN",
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function validBookingPayload(tripId, travelerId, seatsBooked = 2, priceKes = 14500, overrides = {}) {
  const ts = new Date(Date.now() - 1000);
  return {
    tripId,
    tripTitle: "Maasai Mara 4x4 Overland",
    tripOrigin: "Nairobi",
    tripDestination: "Maasai Mara",
    tripDepartureDate: "2027-02-14",
    tripCoverKey: "maasai_mara",
    hostId: ALICE_UID,
    travelerId,
    travelerName: "Bob Kamau",
    seatsBooked,
    totalPriceKes: seatsBooked * priceKes,
    pickupNote: "Westlands stage",
    confirmationCode: "MSF-8294A",
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

async function seedHostVerification(uid) {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("hostVerifications").doc(uid).set(validHostVerification(uid));
  });
}

async function seedMemberProfile(uid, name = "Traveler") {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(uid).set(validMemberProfile(uid, { fullName: name }));
  });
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

test("Viewers can browse OPEN/FULL trips and public profiles, but cannot write or read private docs", async () => {
  await seedHostVerification(ALICE_UID);
  await seedMemberProfile(ALICE_UID, "Alice Wanjiku");
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("trips").doc("trip_open").set(validTripPayload());
    await ctx.firestore().collection("trips").doc("trip_cancelled").set(validTripPayload({ status: "CANCELLED" }));
    await ctx.firestore().collection("publicProfiles").doc(ALICE_UID).set(validPublicProfile({ hostVerificationState: "PENDING_REVIEW" }));
  });

  const unauthDb = testEnv.unauthenticatedContext().firestore();

  // Allowed for viewers
  await assertSucceeds(unauthDb.collection("trips").where("status", "in", ["OPEN", "FULL"]).get());
  await assertSucceeds(unauthDb.collection("trips").doc("trip_open").get());
  await assertSucceeds(unauthDb.collection("publicProfiles").doc(ALICE_UID).get());

  // Denied for viewers
  await assertFails(unauthDb.collection("trips").doc("trip_cancelled").get());
  await assertFails(unauthDb.collection("trips").doc("trip_new").set(validTripPayload()));
  await assertFails(unauthDb.collection("bookings").where("travelerId", "==", ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("hostVerifications").doc(ALICE_UID).get());
});

test("Host verification is strictly private, cannot self-approve VERIFIED, and gates trip creation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Unverified host CANNOT publish a trip
  await assertFails(aliceDb.collection("trips").doc("trip_unverified").set(validTripPayload()));

  // Cannot self-approve as VERIFIED
  await assertFails(
    aliceDb.collection("hostVerifications").doc(ALICE_UID).set(validHostVerification(ALICE_UID, { status: "VERIFIED" }))
  );

  // Cannot submit without consent
  await assertFails(
    aliceDb.collection("hostVerifications").doc(ALICE_UID).set(validHostVerification(ALICE_UID, { consentAccepted: false }))
  );

  // Cannot set publicProfile to PENDING_REVIEW before hostVerifications doc exists
  await assertFails(
    aliceDb.collection("publicProfiles").doc(ALICE_UID).set(validPublicProfile({ hostVerificationState: "PENDING_REVIEW" }))
  );

  // Valid host verification submission succeeds
  await assertSucceeds(
    aliceDb.collection("hostVerifications").doc(ALICE_UID).set(validHostVerification(ALICE_UID))
  );

  // Strictly private: Bob CANNOT read or list Alice's verification docs
  await assertFails(bobDb.collection("hostVerifications").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("hostVerifications").get());

  // Owner CAN read own doc
  await assertSucceeds(aliceDb.collection("hostVerifications").doc(ALICE_UID).get());

  // Now Alice can mark publicProfile PENDING_REVIEW (still cannot forge VERIFIED)
  await assertFails(
    aliceDb.collection("publicProfiles").doc(ALICE_UID).set(validPublicProfile({ hostVerificationState: "VERIFIED" }))
  );
  await assertSucceeds(
    aliceDb.collection("publicProfiles").doc(ALICE_UID).set(validPublicProfile({ hostVerificationState: "PENDING_REVIEW" }))
  );

  // Now Alice CAN publish a trip
  await assertSucceeds(aliceDb.collection("trips").doc("trip_mara_verified").set(validTripPayload()));
});

test("Member profile is private and required before booking seats", async () => {
  await seedHostVerification(ALICE_UID);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const carolDb = testEnv.authenticatedContext(CAROL_UID).firestore();
  const tripId = "trip_profile_gate";

  await assertSucceeds(aliceDb.collection("trips").doc(tripId).set(validTripPayload({ totalSeats: 4 })));

  const bobBookingId = `${tripId}_${BOB_UID}`;
  const bobTripRef = bobDb.collection("trips").doc(tripId);
  const bobBookingRef = bobDb.collection("bookings").doc(bobBookingId);

  // Bob has NO member profile yet -> booking MUST fail
  const blockedBatch = bobDb.batch();
  blockedBatch.set(bobBookingRef, validBookingPayload(tripId, BOB_UID, 1, 14500));
  blockedBatch.update(bobTripRef, { seatsBooked: 1, status: "OPEN", updatedAt: new Date(Date.now() - 500) });
  await assertFails(blockedBatch.commit());

  // Bob creates his member profile (with photo) + public profile in a batch
  const profileBatch = bobDb.batch();
  profileBatch.set(bobDb.collection("users").doc(BOB_UID), validMemberProfile(BOB_UID));
  profileBatch.set(bobDb.collection("publicProfiles").doc(BOB_UID), validPublicProfile({ displayName: "Bob Kamau", photoType: "Passport / Headshot" }));
  await assertSucceeds(profileBatch.commit());

  // Privacy: Carol CANNOT read Bob's private /users/{uid} doc
  await assertFails(carolDb.collection("users").doc(BOB_UID).get());
  await assertSucceeds(bobDb.collection("users").doc(BOB_UID).get());

  // Now Bob CAN book seats
  const okBatch = bobDb.batch();
  okBatch.set(bobBookingRef, validBookingPayload(tripId, BOB_UID, 2, 14500));
  okBatch.update(bobTripRef, { seatsBooked: 2, status: "OPEN", updatedAt: new Date(Date.now() - 500) });
  await assertSucceeds(okBatch.commit());
});

test("Host can create, edit, list, and cancel own trip; cannot include id or spoof hostId", async () => {
  await seedHostVerification(ALICE_UID);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const tripRef = aliceDb.collection("trips").doc("trip_mara_1");

  await assertSucceeds(tripRef.set(validTripPayload()));
  await assertFails(aliceDb.collection("trips").doc("trip_spoof").set(validTripPayload({ hostId: BOB_UID })));
  await assertFails(aliceDb.collection("trips").doc("trip_extra").set(validTripPayload({ id: "trip_extra" })));
  await assertFails(
    aliceDb.collection("trips").doc("trip_future").set(validTripPayload({ createdAt: new Date(Date.now() + 60000) }))
  );

  await assertSucceeds(
    tripRef.update({ title: "Maasai Mara Migration Run", priceKes: 15500, updatedAt: new Date(Date.now() - 500) })
  );
  await assertFails(tripRef.update({ createdAt: new Date(Date.now() - 500), updatedAt: new Date(Date.now() - 500) }));

  await assertSucceeds(aliceDb.collection("trips").where("status", "in", ["OPEN", "FULL"]).get());
  await assertSucceeds(aliceDb.collection("trips").where("hostId", "==", ALICE_UID).get());
  await assertFails(aliceDb.collection("trips").get());

  await assertSucceeds(tripRef.update({ status: "CANCELLED", updatedAt: new Date(Date.now() - 100) }));
  await assertFails(tripRef.update({ title: "Reopen attempt", status: "OPEN", updatedAt: new Date(Date.now()) }));
});

test("Traveler can atomically book, submit payment ref, host marks PAID, and cancel", async () => {
  await seedHostVerification(ALICE_UID);
  await seedMemberProfile(ALICE_UID, "Alice Wanjiku");
  await seedMemberProfile(BOB_UID, "Bob Kamau");

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const carolDb = testEnv.authenticatedContext(CAROL_UID).firestore();
  const tripId = "trip_mpesa_pay";

  await assertSucceeds(
    aliceDb.collection("trips").doc(tripId).set(
      validTripPayload({
        totalSeats: 6,
        priceKes: 10000,
        paymentMethod: "M-Pesa Send Money",
        paymentNumber: "0712345678",
        paymentAccount: "Alice Wanjiku",
      })
    )
  );

  const bobBookingId = `${tripId}_${BOB_UID}`;
  const bobBookingRef = bobDb.collection("bookings").doc(bobBookingId);
  const bobTripRef = bobDb.collection("trips").doc(tripId);
  const aliceBookingRef = aliceDb.collection("bookings").doc(bobBookingId);

  // Own non-existent booking get succeeds; Carol probing fails
  await assertSucceeds(bobBookingRef.get());
  await assertFails(carolDb.collection("bookings").doc(bobBookingId).get());

  // Reject creating booking pre-marked as PAID
  const badCreate = bobDb.batch();
  badCreate.set(
    bobBookingRef,
    validBookingPayload(tripId, BOB_UID, 2, 10000, {
      paymentMethod: "M-Pesa Send Money",
      hostPaymentNumber: "0712345678",
      payerPhone: "0722000111",
      paymentStatus: "PAID",
    })
  );
  badCreate.update(bobTripRef, { seatsBooked: 2, status: "OPEN", updatedAt: new Date(Date.now() - 100) });
  await assertFails(badCreate.commit());

  // Valid create with PENDING paymentStatus
  const goodCreate = bobDb.batch();
  goodCreate.set(
    bobBookingRef,
    validBookingPayload(tripId, BOB_UID, 2, 10000, {
      paymentMethod: "M-Pesa Send Money",
      hostPaymentNumber: "0712345678",
      hostPaymentAccount: "Alice Wanjiku",
      payerPhone: "0722000111",
      paymentStatus: "PENDING",
    })
  );
  goodCreate.update(bobTripRef, { seatsBooked: 2, status: "OPEN", updatedAt: new Date(Date.now() - 100) });
  await assertSucceeds(goodCreate.commit());

  // Traveler submits ref
  await assertSucceeds(
    bobBookingRef.update({
      payerPhone: "0722000111",
      paymentRef: "TK84XY92AB",
      paymentStatus: "REFERENCE_SUBMITTED",
      updatedAt: new Date(Date.now() - 50),
    })
  );

  // Traveler cannot self-mark PAID
  await assertFails(bobBookingRef.update({ paymentStatus: "PAID", updatedAt: new Date(Date.now() - 20) }));

  // Host marks PAID
  await assertSucceeds(aliceBookingRef.update({ paymentStatus: "PAID", updatedAt: new Date(Date.now() - 10) }));

  // Cancel booking frees seats back to 0
  const cancelBatch = bobDb.batch();
  cancelBatch.delete(bobBookingRef);
  cancelBatch.update(bobTripRef, { seatsBooked: 0, status: "OPEN", updatedAt: new Date(Date.now() - 5) });
  await assertSucceeds(cancelBatch.commit());
});

test("Stories/clips support viewer browsing, https URL validation, atomic likes, comments, and host page queries", async () => {
  await seedHostVerification(ALICE_UID);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const carolDb = testEnv.authenticatedContext(CAROL_UID).firestore();
  const viewerDb = testEnv.unauthenticatedContext().firestore();

  const ts = new Date(Date.now() - 2000);
  const baseStory = (overrides = {}) => ({
    authorId: ALICE_UID,
    authorName: "Alice Wanjiku",
    authorRole: "HOST",
    hostId: ALICE_UID,
    hostName: "Alice Wanjiku",
    linkedTripId: "trip_mara_1",
    linkedTripTitle: "Maasai Mara 4x4 Overland",
    mediaType: "CLIP",
    mediaBase64: SAMPLE_B64,
    videoUrl: "https://youtube.com/shorts/demo123",
    durationSec: 22,
    caption: "Sunrise game drive across the Mara plains!",
    location: "Maasai Mara",
    likesCount: 0,
    commentsCount: 0,
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  });

  // Seed host trip so viewer host page query is verified
  await assertSucceeds(aliceDb.collection("trips").doc("trip_mara_1").set(validTripPayload()));

  // Viewer CANNOT create a story
  await assertFails(viewerDb.collection("stories").doc("story_1").set(baseStory()));

  // Reject unsafe non-https videoUrl
  await assertFails(
    aliceDb.collection("stories").doc("story_bad_url").set(baseStory({ videoUrl: "javascript:alert(1)" }))
  );
  await assertFails(
    aliceDb.collection("stories").doc("story_http").set(baseStory({ videoUrl: "http://example.com/v.mp4" }))
  );

  // Host creates clip successfully
  const storyRefAlice = aliceDb.collection("stories").doc("story_1");
  await assertSucceeds(storyRefAlice.set(baseStory()));

  // Viewer can browse stories and host's OPEN/FULL trips
  await assertSucceeds(viewerDb.collection("stories").get());
  await assertSucceeds(
    viewerDb.collection("trips").where("hostId", "==", ALICE_UID).where("status", "in", ["OPEN", "FULL"]).get()
  );

  // Bob likes atomically (+1)
  const storyRefBob = bobDb.collection("stories").doc("story_1");
  const bobLikeRef = storyRefBob.collection("likes").doc(BOB_UID);

  // Standalone likesCount bump WITHOUT like doc MUST fail
  await assertFails(storyRefBob.update({ likesCount: 1, updatedAt: new Date(Date.now() - 500) }));

  const likeBatch = bobDb.batch();
  likeBatch.set(bobLikeRef, { userId: BOB_UID, createdAt: new Date(Date.now() - 500) });
  likeBatch.update(storyRefBob, { likesCount: 1, updatedAt: new Date(Date.now() - 500) });
  await assertSucceeds(likeBatch.commit());

  // Double-like by Bob fails
  const doubleLike = bobDb.batch();
  doubleLike.set(bobLikeRef, { userId: BOB_UID, createdAt: new Date(Date.now() - 200) });
  doubleLike.update(storyRefBob, { likesCount: 2, updatedAt: new Date(Date.now() - 200) });
  await assertFails(doubleLike.commit());

  // Bob posts a comment atomically
  const commentRefBob = storyRefBob.collection("comments").doc("c_bob_1");
  const commentBatch = bobDb.batch();
  commentBatch.set(commentRefBob, {
    storyId: "story_1",
    authorId: BOB_UID,
    authorName: "Bob Kamau",
    text: "Incredible view! Booking the next run.",
    createdAt: new Date(Date.now() - 300),
  });
  commentBatch.update(storyRefBob, { commentsCount: 1, updatedAt: new Date(Date.now() - 300) });
  await assertSucceeds(commentBatch.commit());

  // Viewer can read comments
  await assertSucceeds(viewerDb.collection("stories").doc("story_1").collection("comments").get());

  // Carol CANNOT delete Bob's comment or Alice's story
  await assertFails(carolDb.collection("stories").doc("story_1").collection("comments").doc("c_bob_1").delete());
  await assertFails(carolDb.collection("stories").doc("story_1").delete());

  // Bob unlikes atomically (-1)
  const unlikeBatch = bobDb.batch();
  unlikeBatch.delete(bobLikeRef);
  unlikeBatch.update(storyRefBob, { likesCount: 0, updatedAt: new Date(Date.now() - 100) });
  await assertSucceeds(unlikeBatch.commit());

  // Story author (Alice) can moderate/delete a comment on her story
  await assertSucceeds(storyRefAlice.collection("comments").doc("c_bob_1").delete());
});

test("Host can postpone/resume/complete/call-off trips; traveler can update custom name and review booked trip", async () => {
  await seedHostVerification(ALICE_UID);
  await seedMemberProfile(ALICE_UID, "Alice Wanjiku");
  await seedMemberProfile(BOB_UID, "Bob Kamau");
  await seedMemberProfile(CAROL_UID, "Carol Njeri");

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const carolDb = testEnv.authenticatedContext(CAROL_UID).firestore();
  const viewerDb = testEnv.unauthenticatedContext().firestore();
  const tripId = "trip_lifecycle_1";

  const aliceTripRef = aliceDb.collection("trips").doc(tripId);
  await assertSucceeds(aliceTripRef.set(validTripPayload({ totalSeats: 4, priceKes: 5000 })));

  // Bob books 1 seat with custom booking name
  const bobBookingRef = bobDb.collection("bookings").doc(`${tripId}_${BOB_UID}`);
  const bobTripRef = bobDb.collection("trips").doc(tripId);
  const bookBatch = bobDb.batch();
  bookBatch.set(
    bobBookingRef,
    validBookingPayload(tripId, BOB_UID, 1, 5000, { travelerName: "Roadie Bob" })
  );
  bookBatch.update(bobTripRef, { seatsBooked: 1, status: "OPEN", updatedAt: new Date(Date.now() - 500) });
  await assertSucceeds(bookBatch.commit());

  // Bob updates his custom booking name
  await assertSucceeds(
    bobBookingRef.update({ travelerName: "Captain Bob", updatedAt: new Date(Date.now() - 400) })
  );

  // Carol cannot update Bob's custom booking name
  await assertFails(
    carolDb.collection("bookings").doc(`${tripId}_${BOB_UID}`).update({ travelerName: "Spoof", updatedAt: new Date(Date.now() - 350) })
  );

  // Alice postpones trip to new date with reason
  await assertSucceeds(
    aliceTripRef.update({
      status: "POSTPONED",
      departureDate: "2027-03-20",
      originalDepartureDate: "2027-02-14",
      statusReason: "Heavy rains on Narok road — moved one month forward.",
      updatedAt: new Date(Date.now() - 300),
    })
  );

  // Viewers and travelers can still read postponed trip
  await assertSucceeds(viewerDb.collection("trips").doc(tripId).get());

  // Alice marks trip as COMPLETED
  await assertSucceeds(
    aliceTripRef.update({ status: "COMPLETED", updatedAt: new Date(Date.now() - 200) })
  );

  // Unbooked Carol CANNOT review the trip
  await assertFails(
    carolDb.collection("trips").doc(tripId).collection("reviews").doc(CAROL_UID).set({
      tripId,
      reviewerId: CAROL_UID,
      reviewerName: "Carol",
      rating: 5,
      comment: "Fake review attempt",
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Host Alice CANNOT review her own trip
  await assertFails(
    aliceDb.collection("trips").doc(tripId).collection("reviews").doc(ALICE_UID).set({
      tripId,
      reviewerId: ALICE_UID,
      reviewerName: "Alice",
      rating: 5,
      comment: "Best trip ever hosted by me",
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Booked traveler Bob CAN post and update a review
  const bobReviewRef = bobDb.collection("trips").doc(tripId).collection("reviews").doc(BOB_UID);
  await assertSucceeds(
    bobReviewRef.set({
      tripId,
      reviewerId: BOB_UID,
      reviewerName: "Captain Bob",
      rating: 5,
      comment: "Smooth convoy and unforgettable Mara sunrise!",
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );
  await assertSucceeds(
    bobReviewRef.update({
      rating: 4,
      comment: "Great trip overall, minor delay leaving Nairobi.",
      updatedAt: new Date(Date.now() - 50),
    })
  );

  // Viewers can read reviews
  await assertSucceeds(viewerDb.collection("trips").doc(tripId).collection("reviews").get());

  // Second trip: host calls it off with reason; booked traveler CAN read it, viewer CANNOT
  const callOffId = "trip_calloff_1";
  await assertSucceeds(aliceDb.collection("trips").doc(callOffId).set(validTripPayload()));
  const b2 = bobDb.batch();
  b2.set(bobDb.collection("bookings").doc(`${callOffId}_${BOB_UID}`), validBookingPayload(callOffId, BOB_UID, 1, 14500));
  b2.update(bobDb.collection("trips").doc(callOffId), { seatsBooked: 1, status: "OPEN", updatedAt: new Date(Date.now() - 100) });
  await assertSucceeds(b2.commit());
  await assertSucceeds(
    aliceDb.collection("trips").doc(callOffId).update({
      status: "CANCELLED",
      statusReason: "Vehicle maintenance required.",
      updatedAt: new Date(Date.now() - 50),
    })
  );
  await assertSucceeds(bobDb.collection("trips").doc(callOffId).get());
  await assertFails(viewerDb.collection("trips").doc(callOffId).get());
});

