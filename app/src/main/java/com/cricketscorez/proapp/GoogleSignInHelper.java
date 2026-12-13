package com.cricketscorez.proapp;

import android.app.Activity;

import androidx.core.content.ContextCompat;
import androidx.credentials.Credential;
import androidx.credentials.CredentialManager;
import androidx.credentials.CredentialManagerCallback;
import androidx.credentials.CustomCredential;
import androidx.credentials.GetCredentialRequest;
import androidx.credentials.GetCredentialResponse;
import androidx.credentials.exceptions.GetCredentialCancellationException;
import androidx.credentials.exceptions.GetCredentialException;
import androidx.credentials.exceptions.NoCredentialException;

import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption;
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.GoogleAuthProvider;

/** Google অ্যাকাউন্ট বাছাই (Credential Manager) → Firebase sign-in। Splash ও Login দুই জায়গাতেই। */
public final class GoogleSignInHelper {

    private GoogleSignInHelper() {}

    public interface Result {
        void onSuccess(FirebaseUser user);
        void onCancel();
        void onError(String message);
    }

    public static void signIn(Activity a, Result r) {
        int resId = a.getResources().getIdentifier("default_web_client_id", "string", a.getPackageName());
        FirebaseAuth auth;
        try { auth = FirebaseAuth.getInstance(); } catch (Exception e) { auth = null; }
        if (resId == 0 || auth == null) { r.onError("Google Sign-In is not configured yet"); return; }
        final FirebaseAuth fa = auth;

        GetSignInWithGoogleOption opt = new GetSignInWithGoogleOption.Builder(a.getString(resId)).build();
        GetCredentialRequest req = new GetCredentialRequest.Builder().addCredentialOption(opt).build();

        CredentialManager.create(a).getCredentialAsync(a, req, new android.os.CancellationSignal(),
                ContextCompat.getMainExecutor(a),
                new CredentialManagerCallback<GetCredentialResponse, GetCredentialException>() {
                    @Override public void onResult(GetCredentialResponse res) { handle(a, fa, res.getCredential(), r); }
                    @Override public void onError(GetCredentialException e) {
                        if (e instanceof GetCredentialCancellationException) { r.onCancel(); return; }
                        r.onError(e instanceof NoCredentialException
                                ? "No Google account found on this device"
                                : "Google Sign-In failed: " + e.getMessage());
                    }
                });
    }

    private static void handle(Activity a, FirebaseAuth fa, Credential c, Result r) {
        if (!(c instanceof CustomCredential)
                || !GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL.equals(c.getType())) {
            r.onError("Unexpected credential type");
            return;
        }
        try {
            GoogleIdTokenCredential g = GoogleIdTokenCredential.createFrom(((CustomCredential) c).getData());
            AuthCredential fc = GoogleAuthProvider.getCredential(g.getIdToken(), null);
            fa.signInWithCredential(fc).addOnCompleteListener(a, t -> {
                if (t.isSuccessful() && fa.getCurrentUser() != null) r.onSuccess(fa.getCurrentUser());
                else r.onError("Sign-in failed: " + (t.getException() != null ? t.getException().getMessage() : "unknown error"));
            });
        } catch (Exception e) {
            r.onError("Could not read Google token: " + e.getMessage());
        }
    }
}
