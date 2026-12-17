const {initializeApp} = require("firebase-admin/app");
const {getAuth} = require("firebase-admin/auth");
const {FieldValue, getFirestore} = require("firebase-admin/firestore");
const {onCall, HttpsError} = require("firebase-functions/v2/https");

initializeApp();

const db = getFirestore();

async function requireAdmin(uid) {
  const snapshot = await db.collection("users").doc(uid).get();
  if (!snapshot.exists
      || snapshot.get("role") !== "admin"
      || snapshot.get("locked") !== false) {
    throw new HttpsError("permission-denied", "Chỉ Admin đang hoạt động mới được quản lý tài khoản.");
  }
}

function validateTargetUid(uid) {
  if (typeof uid !== "string" || uid.length < 1 || uid.length > 128 || uid.includes("/")) {
    throw new HttpsError("invalid-argument", "Mã tài khoản không hợp lệ.");
  }
}

function currentActivityDate() {
  const parts = new Intl.DateTimeFormat("en-CA", {
    timeZone: "Asia/Ho_Chi_Minh",
    year: "numeric",
    month: "2-digit",
    day: "2-digit",
  }).formatToParts(new Date());
  const values = Object.fromEntries(parts.map((part) => [part.type, part.value]));
  return `${values.year}-${values.month}-${values.day}`;
}

function validDate(value) {
  if (typeof value !== "string" || !/^\d{4}-\d{2}-\d{2}$/.test(value)) {
    return false;
  }
  const parsed = new Date(`${value}T00:00:00.000Z`);
  return !Number.isNaN(parsed.getTime()) && parsed.toISOString().slice(0, 10) === value;
}

async function setAccountLocked(uid, locked, profile) {
  if (typeof locked !== "boolean") {
    throw new HttpsError("invalid-argument", "Trạng thái khóa không hợp lệ.");
  }

  const auth = getAuth();
  const authUser = await auth.getUser(uid);
  await auth.updateUser(uid, {disabled: locked});
  if (locked) {
    try {
      await auth.revokeRefreshTokens(uid);
    } catch (error) {
      try {
        await auth.updateUser(uid, {disabled: authUser.disabled});
      } catch (rollbackError) {
        console.error("Could not restore account auth state after token revocation failure.", rollbackError);
        throw new HttpsError("internal", "Không thể đồng bộ trạng thái tài khoản.");
      }
      throw error;
    }
  }
  try {
    await profile.ref.update({locked});
  } catch (error) {
    try {
      await auth.updateUser(uid, {disabled: authUser.disabled});
    } catch (rollbackError) {
      console.error("Could not restore account auth state after lock update failure.", rollbackError);
      throw new HttpsError("internal", "Không thể đồng bộ trạng thái tài khoản.");
    }
    throw error;
  }
  return {locked};
}

async function deleteAccount(uid, profile) {
  const auth = getAuth();
  await auth.getUser(uid);
  const profileData = profile.data();
  await profile.ref.delete();
  try {
    await auth.deleteUser(uid);
  } catch (error) {
    try {
      await profile.ref.set(profileData);
    } catch (rollbackError) {
      console.error("Could not restore user profile after account deletion failure.", rollbackError);
      throw new HttpsError("internal", "Không thể hoàn tất hoặc khôi phục hồ sơ tài khoản.");
    }
    throw error;
  }
  return {deleted: true};
}

exports.manageUserAccount = onCall(async (request) => {
  if (!request.auth) {
    throw new HttpsError("unauthenticated", "Bạn cần đăng nhập.");
  }

  await requireAdmin(request.auth.uid);

  const {action, uid} = request.data || {};
  validateTargetUid(uid);
  if (uid === request.auth.uid) {
    throw new HttpsError("failed-precondition", "Không thể quản lý chính tài khoản Admin đang đăng nhập.");
  }

  const profile = await db.collection("users").doc(uid).get();
  if (!profile.exists) {
    throw new HttpsError("not-found", "Không tìm thấy hồ sơ tài khoản.");
  }
  if (profile.get("role") !== "user") {
    throw new HttpsError("failed-precondition", "Chỉ có thể quản lý tài khoản người học.");
  }

  if (action === "setLocked") {
    return setAccountLocked(uid, request.data.locked, profile);
  }
  if (action === "delete") {
    return deleteAccount(uid, profile);
  }
  throw new HttpsError("invalid-argument", "Thao tác tài khoản không hợp lệ.");
});

exports.getAdminOverviewStats = onCall(async (request) => {
  if (!request.auth) {
    throw new HttpsError("unauthenticated", "Bạn cần đăng nhập.");
  }
  await requireAdmin(request.auth.uid);

  const {startDate, endDate} = request.data || {};
  if (!validDate(startDate) || !validDate(endDate) || startDate > endDate) {
    throw new HttpsError("invalid-argument", "Khoảng ngày thống kê không hợp lệ.");
  }
  const rangeDays = (Date.parse(`${endDate}T00:00:00.000Z`)
    - Date.parse(`${startDate}T00:00:00.000Z`)) / 86_400_000 + 1;
  if (rangeDays > 366) {
    throw new HttpsError("invalid-argument", "Khoảng thống kê không được vượt quá 366 ngày.");
  }

  const [accounts, topics, words, activity] = await Promise.all([
    db.collection("users").where("role", "in", ["user", "admin"]).count().get(),
    db.collection("topics").count().get(),
    db.collection("words").count().get(),
    db.collection("daily_active_stats")
      .where("date", ">=", startDate)
      .where("date", "<=", endDate)
      .get(),
  ]);
  const activityByDate = new Map();
  activity.forEach((document) => {
    activityByDate.set(document.get("date"), document.get("activeAccounts") || 0);
  });
  const totalAccounts = accounts.data().count;
  const dailyActivity = [];
  for (let time = Date.parse(`${startDate}T00:00:00.000Z`);
    time <= Date.parse(`${endDate}T00:00:00.000Z`);
    time += 86_400_000) {
    const date = new Date(time).toISOString().slice(0, 10);
    const activeAccounts = Math.min(activityByDate.get(date) || 0, totalAccounts);
    dailyActivity.push({
      date,
      activeAccounts,
      percentage: totalAccounts === 0 ? 0 : (activeAccounts / totalAccounts) * 100,
    });
  }
  return {
    accounts: totalAccounts,
    topics: topics.data().count,
    words: words.data().count,
    dailyActivity,
  };
});

exports.recordDailyActiveUser = onCall(async (request) => {
  if (!request.auth) {
    throw new HttpsError("unauthenticated", "Bạn cần đăng nhập.");
  }
  const profile = await db.collection("users").doc(request.auth.uid).get();
  if (!profile.exists
      || !["user", "admin"].includes(profile.get("role"))
      || profile.get("locked") !== false) {
    throw new HttpsError("permission-denied", "Chỉ tài khoản đang hoạt động mới được ghi nhận.");
  }

  const date = currentActivityDate();
  const event = db.collection("daily_active_user_events")
    .doc(`${request.auth.uid}_${date}`);
  const dailyStats = db.collection("daily_active_stats").doc(date);
  return db.runTransaction(async (transaction) => {
    const recorded = await transaction.get(event);
    if (recorded.exists) {
      return {date, recorded: false};
    }
    transaction.create(event, {
      uid: request.auth.uid,
      date,
      createdAt: FieldValue.serverTimestamp(),
    });
    transaction.set(dailyStats, {
      date,
      activeAccounts: FieldValue.increment(1),
      updatedAt: FieldValue.serverTimestamp(),
    }, {merge: true});
    return {date, recorded: true};
  });
});
