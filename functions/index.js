const {initializeApp} = require("firebase-admin/app");
const {getAuth} = require("firebase-admin/auth");
const {getFirestore} = require("firebase-admin/firestore");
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
