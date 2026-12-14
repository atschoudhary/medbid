"use client";

import React, { useEffect, useState } from "react";
import { initializeApp, getApps } from "firebase/app";
import { getAuth, GoogleAuthProvider, signInWithPopup, signOut, onAuthStateChanged, User } from "firebase/auth";
import {
  getFirestore,
  collection,
  onSnapshot,
  doc,
  writeBatch,
  serverTimestamp,
  orderBy,
  query,
} from "firebase/firestore";

const firebaseConfig = {
  apiKey: process.env.NEXT_PUBLIC_FIREBASE_API_KEY || "",
  authDomain: process.env.NEXT_PUBLIC_FIREBASE_AUTH_DOMAIN || "",
  projectId: process.env.NEXT_PUBLIC_FIREBASE_PROJECT_ID || "gen-lang-client-0577151616",
};

const DATABASE_ID = "ai-studio-android-medbid-2cbeb465-4375-4f86-ace4-97bf9e616f8b";
const app = getApps().length ? getApps()[0] : initializeApp(firebaseConfig);
const auth = getAuth(app);
const db = getFirestore(app, DATABASE_ID);

export default function AdminDashboardPage() {
  const [user, setUser] = useState<User | null>(null);
  const [pharmacies, setPharmacies] = useState<any[]>([]);
  const [disputes, setDisputes] = useState<any[]>([]);
  const [orders, setOrders] = useState<any[]>([]);
  const [logs, setLogs] = useState<any[]>([]);

  useEffect(() => onAuthStateChanged(auth, setUser), []);

  useEffect(() => {
    if (!user) return;
    const unsubPharm = onSnapshot(collection(db, "pharmacies"), (s) =>
      setPharmacies(s.docs.map((d) => ({ id: d.id, ...d.data() })))
    );
    const unsubOrders = onSnapshot(collection(db, "orders"), (s) =>
      setOrders(s.docs.map((d) => ({ id: d.id, ...d.data() })))
    );
    const unsubDisputes = onSnapshot(collection(db, "disputes"), (s) =>
      setDisputes(s.docs.map((d) => ({ id: d.id, ...d.data() })))
    );
    const unsubLogs = onSnapshot(
      query(collection(db, "adminAuditLogs"), orderBy("createdAt", "desc")),
      (s) => setLogs(s.docs.map((d) => ({ id: d.id, ...d.data() })))
    );
    return () => {
      unsubPharm();
      unsubOrders();
      unsubDisputes();
      unsubLogs();
    };
  }, [user]);

  async function reviewKyc(pharmacy: any, kycStatus: string, reason: string) {
    if (!user) return;
    const approved = kycStatus === "APPROVED";
    const batch = writeBatch(db);
    batch.update(doc(db, "pharmacies", pharmacy.id), {
      kycStatus,
      verified: approved,
      sellingEnabled: approved && ["TRIAL", "ACTIVE"].includes(pharmacy.subscriptionStatus),
      kycNotes: reason,
      updatedAt: serverTimestamp(),
    });
    batch.set(doc(collection(db, "adminAuditLogs")), {
      adminUid: user.uid,
      adminEmail: user.email || "admin",
      action: `KYC_${kycStatus}`,
      targetType: "PHARMACY",
      targetId: pharmacy.id,
      reason,
      createdAt: serverTimestamp(),
    });
    await batch.commit();
  }

  if (!user) {
    return (
      <main className="min-h-screen flex flex-col items-center justify-center bg-slate-50 p-6">
        <h1 className="text-2xl font-bold text-slate-900 mb-2">MedBid Admin Web Portal</h1>
        <p className="text-slate-600 mb-6">Sign in with your authorized Admin Google account (ats7531331@gmail.com).</p>
        <button
          onClick={() => signInWithPopup(auth, new GoogleAuthProvider())}
          className="px-5 py-2.5 rounded-lg bg-teal-700 text-white font-semibold"
        >
          Sign in with Google
        </button>
      </main>
    );
  }

  return (
    <main className="min-h-screen bg-slate-50 p-8 max-w-6xl mx-auto space-y-8">
      <header className="flex items-center justify-between">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">MedBid Pakistan Operations</h1>
          <p className="text-sm text-slate-600">Signed in as {user.email}</p>
        </div>
        <button onClick={() => signOut(auth)} className="px-4 py-2 border rounded-lg bg-white text-sm">
          Sign Out
        </button>
      </header>

      <section className="grid grid-cols-2 md:grid-cols-4 gap-4">
        <div className="bg-white p-4 rounded-xl border">
          <div className="text-xs text-slate-500">Pharmacies</div>
          <div className="text-2xl font-bold text-teal-700">{pharmacies.length}</div>
        </div>
        <div className="bg-white p-4 rounded-xl border">
          <div className="text-xs text-slate-500">Pending KYC</div>
          <div className="text-2xl font-bold text-amber-600">
            {pharmacies.filter((p) => ["SUBMITTED", "UNDER_REVIEW", "NEEDS_CORRECTION"].includes(p.kycStatus)).length}
          </div>
        </div>
        <div className="bg-white p-4 rounded-xl border">
          <div className="text-xs text-slate-500">Orders</div>
          <div className="text-2xl font-bold text-slate-900">{orders.length}</div>
        </div>
        <div className="bg-white p-4 rounded-xl border">
          <div className="text-xs text-slate-500">Open Disputes</div>
          <div className="text-2xl font-bold text-rose-600">
            {disputes.filter((d) => ["OPEN", "UNDER_REVIEW"].includes(d.status)).length}
          </div>
        </div>
      </section>

      <section className="bg-white rounded-xl border p-5">
        <h2 className="text-lg font-bold mb-4">Pharmacy KYC & Subscription Queue</h2>
        <div className="space-y-3">
          {pharmacies.map((p) => (
            <div key={p.id} className="flex flex-col md:flex-row md:items-center justify-between border rounded-lg p-3 gap-3">
              <div>
                <div className="font-semibold">{p.storeName} ({p.cityName})</div>
                <div className="text-xs text-slate-500">
                  License: {p.licenseNumber} • KYC: {p.kycStatus} • Sub: {p.subscriptionPlan} ({p.subscriptionStatus})
                </div>
              </div>
              <div className="flex gap-2">
                <button
                  onClick={() => reviewKyc(p, "APPROVED", "Approved from Admin Web Dashboard")}
                  className="px-3 py-1.5 rounded bg-emerald-600 text-white text-xs font-semibold"
                >
                  Approve
                </button>
                <button
                  onClick={() => reviewKyc(p, "NEEDS_CORRECTION", "Please re-upload clearer license copy")}
                  className="px-3 py-1.5 rounded bg-amber-500 text-white text-xs font-semibold"
                >
                  Correction
                </button>
                <button
                  onClick={() => reviewKyc(p, "SUSPENDED", "Suspended by Admin")}
                  className="px-3 py-1.5 rounded bg-rose-600 text-white text-xs font-semibold"
                >
                  Suspend
                </button>
              </div>
            </div>
          ))}
        </div>
      </section>

      <section className="bg-white rounded-xl border p-5">
        <h2 className="text-lg font-bold mb-3">Recent Immutable Audit Logs</h2>
        <div className="space-y-2 text-sm">
          {logs.slice(0, 20).map((log) => (
            <div key={log.id} className="border-b pb-2">
              <span className="font-semibold">{log.action}</span> — {log.targetType}:{log.targetId} ({log.reason})
            </div>
          ))}
        </div>
      </section>
    </main>
  );
}
