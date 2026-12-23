# Firebase setup (free Spark plan) — Email + Google login, user data in Firestore

The app already contains all the code. You only need to connect it to a Firebase project.

## 1. Create the project (2 min)
1. https://console.firebase.google.com → **Add project** → name `Crescendo` → Analytics off → Create.
2. Project overview → **Android icon** (Add app):
   - Package name: `com.lxzrvi.crescendo`
   - Debug signing SHA-1: `99:A9:03:64:EC:0A:6E:47:0B:03:FB:2E:80:49:EC:06:B9:A2:1F:43`
   - Register app → **Download `google-services.json`**.
3. Put the file at **`app/google-services.json`** and commit it.
   (It is safe to commit for Android — the API key is restricted by package + SHA-1.)

> SHA-1 above comes from `app/debug.keystore`, which is committed, so local builds **and** GitHub
> Actions builds share the same signature. For a Play-Store release key, add its SHA-1 too
> (Project settings → Your apps → Add fingerprint).

## 2. Turn on sign-in methods
Build → **Authentication** → Get started → **Sign-in method**:
- **Email/Password** → Enable → Save
- **Google** → Enable → pick a support email → Save
  (Firebase creates the Web client ID that Google Sign-In needs. **Re-download `google-services.json`
  after enabling Google** so the file contains it.)

## 3. Create the database for user data
Build → **Firestore Database** → Create database → location `asia-south1` (Mumbai) → **Start in production mode**.
Then **Rules** tab → paste → Publish:

```
rules_version = '2';
service cloud.firestore {
  match /databases/{database}/documents {
    // Each signed-in user can read/write only their own profile
    match /users/{uid} {
      allow read, write: if request.auth != null && request.auth.uid == uid;
    }
  }
}
```

The app writes `users/{uid}` = `{ uid, email, displayName, photoUrl, provider, createdAt, lastLoginAt }`
on every login (see `auth/AuthManager.kt`).

## 4. Free-tier limits (Spark)
| Service | Free |
|---|---|
| Auth (email + Google) | Unlimited users |
| Firestore | 1 GiB storage · 50K reads · 20K writes · 20K deletes **per day** |
| Hosting/Functions | not needed |

No card required. Google only asks for billing if you upgrade to Blaze.

## 5. Done
Push the commit with `google-services.json`. GitHub Actions picks it up, the `google-services`
plugin is applied automatically (see `app/build.gradle.kts`), and Email / Google / Guest all work.
