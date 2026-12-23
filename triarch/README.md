# TRIARCH
**Three kings. One throne.** — by Jashan

Three-player hexagonal chess for Android. Native Kotlin + Jetpack Compose, online play through your own free
Supabase project, and an APK built automatically by GitHub Actions.

* 91-cell hexagonal board, white / black / gray armies (classic green board + Lichess piece set)
* Username + password sign-in (no e-mail), editable profile, avatar colour, bio, stats
* **Create lobby** (5-letter code, share sheet) and **Join lobby**
* Two win modes: **Last King Standing** and **Material Points**
* Checkmated players' pieces vanish; stalemate skips the turn (draw if only two remain)
* Your army always sits at the bottom of *your* screen; legal-move dots, check glow, last-move highlight, sliding moves
* Rematch, resume an unfinished game, resign

---------------------------------------------------------------------

## 1 · Backend (Supabase) — already set up
The project **triarch** is configured in `gradle.properties` and the database schema from
[`supabase/schema.sql`](supabase/schema.sql) is applied. The one manual switch:

* Supabase dashboard → **Authentication → Sign In / Providers → Email** → turn **OFF "Confirm email"** → Save.
  (Players sign in with just a username; the app maps it to `username@mailinator.com`. No mail is ever sent.)

Want your own backend instead? Create a free Supabase project, run `supabase/schema.sql` in the SQL Editor,
and put its URL + anon key into `gradle.properties` (or set GitHub repo variables `SUPABASE_URL` / `SUPABASE_ANON_KEY`).
The anon key is meant to be public; row level security in `schema.sql` protects the data.

## 2 · Build the APK with GitHub Actions
1. Push to `main` (or **Actions → Build Triarch APK → Run workflow**). First build takes ~5 minutes.
   The workflow downloads fonts + chess pieces (`tools/fetch_assets.sh`), builds, and publishes the APK.
2. Open the repo's **Releases** page → **Triarch – latest build** → download **Triarch.apk**.
   Send that link to your friends. On Android: open the APK → allow "install unknown apps" → install.
   Every new build installs *over* the old one (same signing key); accounts and stats live on Supabase.

Building locally: run `bash tools/fetch_assets.sh` once, then `gradle :app:assembleRelease` (JDK 17, Android SDK 34).

## 3 · Play

One person taps **Create lobby**, picks a mode, shares the code. The two friends tap **Join lobby**.
When all three seats are filled the host taps **Start game**. A random player moves first.

## Rules in 30 seconds
* Turns: you → player on your right → player on your left.
* **Rook** slides across hex edges · **Bishop** slides through corners (stays on its shade; each player has 3) ·
  **Queen** both · **Knight** leaps to the 12 cells three steps away off the straight lines · **King** one step (12 neighbours).
* **Pawn** moves straight ahead (2 on its first move), captures on the two forward diagonals, promotes to queen at the board edge.
* You may never end your move with your king attacked by *either* rival. No legal move while in check = checkmate → your pieces vanish.
* **Last King Standing:** last king alive wins. **Material Points:** captures score P1 N3 B3 R5 Q9; the game ends at the first checkmate/resignation and the top score wins.
* Kings cannot be captured. No castling, no en passant.

## Troubleshooting
| Problem | Fix |
|---|---|
| "Backend setup needed: turn off Confirm email" | Step 1 (Authentication → Email → Confirm email OFF). |
| Sign-up says e-mail domain rejected | Add repo variable `AUTH_EMAIL_DOMAIN` = a normal domain such as `gmail.com` (nothing is ever sent) and rebuild. Existing accounts keep their old domain, so do this before friends sign up. |
| "Profile not found" | `schema.sql` wasn't applied to your Supabase project. |
| Build fails | Open the failed Actions run, copy the red error and send it to whoever helps you (or open an issue). |

## Project layout
```
app/src/main/java/com/jashan/triarch/
  game/   Hex.kt · Engine.kt · GameState.kt   pure-Kotlin rules (no Android) – self-test in tools/engine-selftest
  data/   SupaApi.kt · Models.kt · SessionStore.kt   Supabase Auth + REST over OkHttp
  vm/     AppViewModel.kt      sign-in, lobbies, polling, optimistic moves, conflict handling
  ui/     Theme · Components · Board · Screens · GameScreens
supabase/schema.sql            tables, row level security, RPC functions, stat triggers
tools/fetch_assets.sh          downloads fonts + pieces, restores signing key
tools/convert_pieces.py        SVG → Android vector drawables
.github/workflows/build.yml    CI: build + publish the APK
```

## Ideas for later
Chess clocks, in-game chat, pawn-promotion picker, sound effects, move history, push notifications, bots.
