import type React from "react";
import { useEffect, useState } from "react";
import PageBreadcrumb from "../components/common/PageBreadCrumb";
import PageMeta from "../components/common/PageMeta";
import { API_BASE_URL, apiPut } from "../api/apiClient";
import { uploadPlayerPhoto } from "../api/playersApi";
import { useAuth, type CurrentUser } from "../context/AuthContext";

export default function UserProfiles() {
  const { user, loading, refreshUser } = useAuth();
  const [displayName, setDisplayName] = useState("");
  const [phoneNumber, setPhoneNumber] = useState("");
  const [saving, setSaving] = useState(false);
  const [uploadingPhoto, setUploadingPhoto] = useState(false);
  const [error, setError] = useState("");
  const [message, setMessage] = useState("");
  const [photoVersion, setPhotoVersion] = useState(Date.now());

  useEffect(() => {
    setDisplayName(user?.displayName ?? "");
    setPhoneNumber(user?.phoneNumber ?? "");
  }, [user?.displayName, user?.phoneNumber]);

  async function handleSave(event: React.FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!displayName.trim()) {
      setError("Display name is required.");
      return;
    }
    try {
      setSaving(true);
      setError("");
      setMessage("");
      await apiPut<CurrentUser>("/api/auth/profile", {
        displayName: displayName.trim(),
        phoneNumber: phoneNumber.trim() || null,
      });
      await refreshUser();
      setMessage("Profile updated successfully.");
    } catch (err) {
      setError(err instanceof Error ? err.message : "Unable to update profile.");
    } finally {
      setSaving(false);
    }
  }

  async function handlePhotoUpload(event: React.ChangeEvent<HTMLInputElement>) {
    const file = event.target.files?.[0];
    event.target.value = "";
    if (!file || !user?.playerProfile.playerId) return;
    if (!["image/jpeg", "image/png"].includes(file.type)) {
      setError("Choose a JPEG or PNG image.");
      return;
    }
    if (file.size > 5 * 1024 * 1024) {
      setError("Player photos must be 5 MB or smaller.");
      return;
    }
    try {
      setUploadingPhoto(true);
      setError("");
      setMessage("");
      await uploadPlayerPhoto(user.playerProfile.playerId, file);
      setPhotoVersion(Date.now());
      setMessage("Player photo uploaded successfully.");
    } catch (err) {
      setError(err instanceof Error ? err.message : "Unable to upload player photo.");
    } finally {
      setUploadingPhoto(false);
    }
  }

  const photoUrl = user?.playerProfile.playerId
    ? `${API_BASE_URL}/api/public/players/${user.playerProfile.playerId}/photo?v=${photoVersion}`
    : null;
  const initials = (user?.displayName ?? "CL")
    .split(/\s+/)
    .filter(Boolean)
    .slice(0, 2)
    .map((part) => part[0]?.toUpperCase() ?? "")
    .join("");

  return (
    <>
      <PageMeta title="My Profile | CricketLocal" description="Manage your CricketLocal account profile." />
      <PageBreadcrumb pageTitle="My Profile" />
      <div className="space-y-5">
        <section className="rounded-2xl border border-gray-200 bg-white p-5 dark:border-gray-800 dark:bg-white/[0.03] lg:p-6">
          <div className="flex flex-col gap-4 sm:flex-row sm:items-center">
            <div className="relative flex h-24 w-24 shrink-0 items-center justify-center overflow-hidden rounded-full border border-gray-200 bg-brand-50 text-2xl font-bold text-brand-600 dark:border-gray-700 dark:bg-brand-500/10 dark:text-brand-300">
              {initials}
              {photoUrl && (
                <img
                  src={photoUrl}
                  alt={user?.displayName ?? "Player"}
                  className="absolute inset-0 h-full w-full object-cover"
                  onError={(event) => event.currentTarget.remove()}
                />
              )}
            </div>
            <div className="min-w-0">
              <h2 className="text-xl font-semibold text-gray-800 dark:text-white/90">
                {loading ? "Loading profile..." : user?.displayName ?? "Profile"}
              </h2>
              <p className="mt-1 text-sm text-gray-500 dark:text-gray-400">{user?.email}</p>
              <div className="mt-2 flex flex-wrap items-center gap-2">
                <span className="rounded-full bg-gray-100 px-3 py-1 text-xs font-semibold text-gray-700 dark:bg-white/10 dark:text-gray-300">
                  {user?.role?.replace(/_/g, " ") ?? "Account"}
                </span>
                {user?.demoAccount && (
                  <span className="rounded-full bg-amber-100 px-3 py-1 text-xs font-semibold text-amber-800 dark:bg-amber-500/10 dark:text-amber-300">
                    Public demo account
                  </span>
                )}
              </div>
            </div>
            {user?.playerProfile.playerId && (
              <div className="sm:ml-auto">
                <label className="inline-flex cursor-pointer items-center rounded-lg border border-gray-300 px-4 py-2.5 text-sm font-medium text-gray-700 hover:bg-gray-50 dark:border-gray-700 dark:text-gray-300 dark:hover:bg-white/[0.04]">
                  {uploadingPhoto ? "Uploading..." : "Upload player photo"}
                  <input
                    type="file"
                    accept="image/jpeg,image/png"
                    className="sr-only"
                    disabled={uploadingPhoto}
                    onChange={handlePhotoUpload}
                  />
                </label>
                <p className="mt-1 text-xs text-gray-500">JPEG or PNG · up to 5 MB</p>
              </div>
            )}
          </div>
          {!user?.playerProfile.playerId && !loading && (
            <p className="mt-4 text-sm text-gray-500 dark:text-gray-400">
              Your login is not linked to a player profile yet. Ask your team administrator to link your player record before uploading a playing photo.
            </p>
          )}
        </section>

        <section className="rounded-2xl border border-gray-200 bg-white p-5 dark:border-gray-800 dark:bg-white/[0.03] lg:p-6">
          <div className="mb-5">
            <h3 className="text-lg font-semibold text-gray-800 dark:text-white/90">Personal information</h3>
            <p className="mt-1 text-sm text-gray-500 dark:text-gray-400">
              Update your account name and contact number. Your verified Google email is read-only.
            </p>
          </div>
          {error && (
            <div role="alert" className="mb-4 rounded-lg border border-error-200 bg-error-50 px-4 py-3 text-sm text-error-700 dark:border-error-500/20 dark:bg-error-500/10 dark:text-error-300">
              {error}
            </div>
          )}
          {message && (
            <div role="status" className="mb-4 rounded-lg border border-success-200 bg-success-50 px-4 py-3 text-sm text-success-700 dark:border-success-500/20 dark:bg-success-500/10 dark:text-success-300">
              {message}
            </div>
          )}
          <form onSubmit={handleSave} className="max-w-2xl space-y-5">
            <div>
              <label className="mb-1.5 block text-sm font-medium text-gray-700 dark:text-gray-300">Display name</label>
              <input
                value={displayName}
                onChange={(event) => setDisplayName(event.target.value)}
                maxLength={100}
                required
                disabled={loading || saving}
                className="h-11 w-full rounded-lg border border-gray-300 bg-transparent px-4 text-sm text-gray-800 outline-none focus:border-brand-500 disabled:opacity-60 dark:border-gray-700 dark:text-white"
              />
            </div>
            <div>
              <label className="mb-1.5 block text-sm font-medium text-gray-700 dark:text-gray-300">Email address</label>
              <input
                value={user?.email ?? ""}
                readOnly
                className="h-11 w-full rounded-lg border border-gray-200 bg-gray-50 px-4 text-sm text-gray-500 dark:border-gray-800 dark:bg-white/[0.03] dark:text-gray-400"
              />
            </div>
            <div>
              <label className="mb-1.5 block text-sm font-medium text-gray-700 dark:text-gray-300">Phone number</label>
              <input
                type="tel"
                value={phoneNumber}
                onChange={(event) => setPhoneNumber(event.target.value)}
                maxLength={20}
                disabled={loading || saving}
                placeholder="Enter contact number"
                className="h-11 w-full rounded-lg border border-gray-300 bg-transparent px-4 text-sm text-gray-800 outline-none focus:border-brand-500 disabled:opacity-60 dark:border-gray-700 dark:text-white"
              />
            </div>
            <div className="flex justify-end">
              <button
                type="submit"
                disabled={loading || saving || !displayName.trim()}
                className="rounded-lg bg-brand-500 px-5 py-2.5 text-sm font-semibold text-white hover:bg-brand-600 disabled:cursor-not-allowed disabled:opacity-50"
              >
                {saving ? "Saving..." : "Save profile"}
              </button>
            </div>
          </form>
        </section>
      </div>
    </>
  );
}
