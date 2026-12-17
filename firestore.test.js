const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const DRIVER_UID = "driver_alice_101";
const PASSENGER_UID = "passenger_bob_202";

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

function buildValidTripPayload(driverId, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    driverId,
    driverName: "Tariq Mahmood",
    companyId: "shalimar",
    busNumber: "SHL-402",
    routeName: "Lahore -> Islamabad",
    originCity: "Lahore",
    destinationCity: "Islamabad",
    nextStop: "Kallar Kahar",
    status: "active",
    latitude: 31.5204,
    longitude: 74.3587,
    speedKmh: 84.5,
    bearing: 315.0,
    etaMinutes: 140,
    seatStatus: "available",
    startedAt: now,
    updatedAt: now,
    ...overrides,
  };
}

test("Unauthenticated user: cannot read or write bus_trips, users, or saved_routes", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("bus_trips").where("status", "==", "active").get());
  await assertFails(unauthDb.collection("bus_trips").doc("trip_1").set(buildValidTripPayload(DRIVER_UID)));
  await assertFails(unauthDb.collection("users").doc(DRIVER_UID).get());
  await assertFails(unauthDb.collection("users").doc(DRIVER_UID).collection("saved_routes").get());
});

test("Driver creates trip, updates live GPS ping & status, and is locked after ending trip", async () => {
  const driverDb = testEnv.authenticatedContext(DRIVER_UID).firestore();
  const tripRef = driverDb.collection("bus_trips").doc("trip_shl_402");

  // 1. Valid create (no @DocumentId `id` field)
  await assertSucceeds(tripRef.set(buildValidTripPayload(DRIVER_UID)));

  // 2. Reject create with @DocumentId `id` field or invalid companyId or spoofed driverId
  await assertFails(
    driverDb.collection("bus_trips").doc("trip_extra_id").set(
      buildValidTripPayload(DRIVER_UID, { id: "trip_extra_id" })
    )
  );
  await assertFails(
    driverDb.collection("bus_trips").doc("trip_bad_company").set(
      buildValidTripPayload(DRIVER_UID, { companyId: "unknown_bus" })
    )
  );
  await assertFails(
    driverDb.collection("bus_trips").doc("trip_spoof").set(
      buildValidTripPayload(PASSENGER_UID)
    )
  );

  // 3. Valid GPS location ping update
  await assertSucceeds(
    tripRef.update({
      latitude: 32.0836,
      longitude: 73.7024,
      speedKmh: 92.0,
      bearing: 320.0,
      etaMinutes: 110,
      nextStop: "Bhera Interchange",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // 4. Reject immutable field mutation (companyId / driverId / startedAt)
  await assertFails(
    tripRef.update({
      companyId: "daewoo",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    tripRef.update({
      startedAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // 5. Reject future timestamp
  await assertFails(
    tripRef.update({
      latitude: 32.1,
      longitude: 73.7,
      speedKmh: 80.0,
      bearing: 310.0,
      etaMinutes: 105,
      nextStop: "Bhera Interchange",
      updatedAt: new Date(Date.now() + 120000),
    })
  );

  // 6. End trip & verify terminal state lock prevents further edits
  await assertSucceeds(
    tripRef.update({
      status: "ended",
      nextStop: "Islamabad Terminal",
      etaMinutes: 0,
      seatStatus: "available",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertFails(
    tripRef.update({
      latitude: 33.6844,
      longitude: 73.0479,
      speedKmh: 0.0,
      bearing: 0.0,
      etaMinutes: 0,
      nextStop: "Islamabad Terminal",
      updatedAt: new Date(Date.now() - 200),
    })
  );
});

test("Passenger can query active/paused company trips, cannot read ended trips or hijack driver trip", async () => {
  const past = new Date(Date.now() - 10000);
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const adminDb = context.firestore();
    await adminDb.collection("bus_trips").doc("active_shalimar").set(
      buildValidTripPayload(DRIVER_UID, { status: "active", startedAt: past, updatedAt: past })
    );
    await adminDb.collection("bus_trips").doc("ended_shalimar").set(
      buildValidTripPayload(DRIVER_UID, { status: "ended", startedAt: past, updatedAt: past })
    );
  });

  const passengerDb = testEnv.authenticatedContext(PASSENGER_UID).firestore();

  // Filtered live queries succeed
  await assertSucceeds(
    passengerDb.collection("bus_trips")
      .where("status", "in", ["active", "paused"])
      .get()
  );
  await assertSucceeds(
    passengerDb.collection("bus_trips")
      .where("companyId", "==", "shalimar")
      .where("status", "in", ["active", "paused"])
      .get()
  );

  // Reading ended trip of another driver fails
  await assertFails(passengerDb.collection("bus_trips").doc("ended_shalimar").get());

  // Unfiltered query on bus_trips fails when ended trip exists
  await assertFails(passengerDb.collection("bus_trips").get());

  // Hijacking or deleting another driver's active trip fails
  await assertFails(
    passengerDb.collection("bus_trips").doc("active_shalimar").update({
      status: "ended",
      nextStop: "Fake",
      etaMinutes: 0,
      seatStatus: "full",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(passengerDb.collection("bus_trips").doc("active_shalimar").delete());
});

test("User profile and saved_routes enforce strict per-user ownership", async () => {
  const driverDb = testEnv.authenticatedContext(DRIVER_UID).firestore();
  const passengerDb = testEnv.authenticatedContext(PASSENGER_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    driverDb.collection("users").doc(DRIVER_UID).set({
      userId: DRIVER_UID,
      displayName: "Tariq",
      role: "driver",
      preferredCompanyId: "daewoo",
      defaultBusNumber: "DW-881",
      defaultRouteName: "Lahore -> Multan",
      languageCode: "ur",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    driverDb.collection("users").doc(DRIVER_UID).update({
      preferredCompanyId: "shalimar",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cross-user access denied
  await assertFails(passengerDb.collection("users").doc(DRIVER_UID).get());
  await assertFails(
    passengerDb.collection("users").doc(DRIVER_UID).update({
      role: "passenger",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Saved routes subcollection
  await assertSucceeds(
    passengerDb.collection("users").doc(PASSENGER_UID).collection("saved_routes").doc("route_1").set({
      companyId: "skyways",
      routeName: "Lahore -> Rawalpindi",
      boardingStop: "Thokar Niaz Baig",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    passengerDb.collection("users").doc(PASSENGER_UID).collection("saved_routes").get()
  );
  await assertFails(
    driverDb.collection("users").doc(PASSENGER_UID).collection("saved_routes").get()
  );
});
