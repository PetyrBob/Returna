# Returna – Student Lost & Found (Android, Kotlin + Jetpack Compose + Supabase)

Returna helps students report lost items, post found items (with photos), browse and filter campus
listings, chat with the finder/owner, and build a reputation by returning items.
All posts, photos, chats and alerts are stored in the cloud with **Supabase**, so every student sees the same data.

## Tech stack

| Layer | What is used |
|---|---|
| UI | Kotlin, Jetpack Compose, Material 3 |
| Navigation | Navigation Compose (`NavHost`, route arguments) |
| State | `ViewModel` + Kotlin `StateFlow` |
| Cloud database | **Supabase** Postgres (tables: `profiles`, `items`, `messages`, `notifications`) |
| Accounts | **Supabase Auth** (email + password) |
| Photos | **Supabase Storage** (public bucket `item-images`) |
| Networking | OkHttp calling the Supabase REST APIs; JSON with Android's `org.json` |
| On the phone | Jetpack DataStore (login session, dark mode, onboarding flag) |
| Images | Coil (`AsyncImage`) |

## Project structure

```
app/src/main/java/com/example/returna/
├── MainActivity.kt
├── data/
│   ├── Item.kt, Message.kt, AppNotification.kt, Contacts.kt   ← data models
│   ├── UserPreferences.kt                                      ← DataStore (session, settings)
│   ├── ReturnaRepository.kt                                    ← single entry point for data
│   └── remote/
│       ├── SupabaseClient.kt   ← HTTP client, API key, token refresh, errors
│       └── ReturnaApi.kt       ← every Supabase call (auth, items, storage, chat, alerts)
├── viewmodel/ReturnaViewModel.kt
├── navigation/  ReturnaApp.kt (NavHost + Scaffold), ReturnaBottomBar.kt, Routes.kt
├── ui/screens/  Onboarding, Auth, Home, Search, Report, ItemDetails, Chat,
│                Conversations, Notifications, Profile  (one file each)
├── ui/components/  ItemCard, ItemThumbnail, StatusPill, FullScreenImageViewer, …
├── ui/theme/
└── util/  Formatters.kt, ImageStorage.kt (photo compression before upload)
supabase/schema.sql   ← tables, security rules (RLS), triggers, storage bucket
```

## Setup

### 1. Supabase (free)
1. Create a project at <https://supabase.com> (free plan).
2. **SQL Editor → New query** → paste everything from [`supabase/schema.sql`](supabase/schema.sql) → **Run**.
3. **Authentication → Sign In / Providers → Email**: turn **off** “Confirm email” for easy testing
   (if it stays on, new users must click the link in their email before signing in).
4. **Project Settings → API**: copy the **Project URL** and the **anon / publishable key**.

### 2. Keys in `local.properties`
Add these two lines to `local.properties` in the project root (this file is **not** uploaded to GitHub):

```properties
SUPABASE_URL=https://YOUR-PROJECT.supabase.co
SUPABASE_ANON_KEY=YOUR-ANON-OR-PUBLISHABLE-KEY
```

### 3. Run
1. Android Studio → **File › Open** → select the project folder → let Gradle sync.
2. Plug in your phone with **USB debugging** on (or use an emulator) → **Run ▶**.

> Free Supabase projects pause after a week without activity. Open the dashboard before a demo.

## Assignment checklist

| Requirement | Where it is |
|---|---|
| **3+ screens with navigation** | 10 destinations in `navigation/ReturnaApp.kt`: Onboarding, Sign in, Home, Search, Report, Item Details, Chat, Messages, Alerts, Profile. Bottom `NavigationBar` + route arguments (`item/{itemId}`, `chat/{userId}`). |
| **Multiple composable functions** | 55+ composables; each screen is split into smaller ones, e.g. `HomeHeader`, `CategoryDropdown`, `PhotoPicker`, `MessageBubble`, `BadgesShelf`, `SettingsSheet`. |
| **Separate Kotlin files by functionality** | `data/`, `data/remote/`, `viewmodel/`, `navigation/`, `ui/screens/` (one file per screen), `ui/components/`, `ui/theme/`, `util/` |
| **Scaffold in at least one screen** | Every screen uses `Scaffold` (top bars, bottom bars, snackbar host). The app shell is also a `Scaffold`. |
| **Save data (local or cloud)** | **Cloud:** Supabase database, auth and storage (`data/remote/`, `supabase/schema.sql`). **Local:** DataStore keeps you signed in and remembers settings (`data/UserPreferences.kt`). |

## Database design (Supabase)

| Table | Purpose | Security (Row Level Security) |
|---|---|---|
| `profiles` | Name of each account (created automatically on sign-up) | Everyone signed in can read; you can edit only your own |
| `items` | Lost / found posts, `image_url` points to Storage | Everyone signed in can read; only the owner can edit/delete |
| `messages` | 1-on-1 chat messages | Only the sender and receiver can read |
| `notifications` | Alerts (match found, new message, item recovered) | Only the owner can read/update/delete |

Database **triggers** create alerts automatically: a new message alerts the receiver, a new post looks for
matching posts (same category, opposite status) and alerts both owners, and marking an item recovered alerts its owner.

## UI design

The screens follow the Returna Figma design (Figma Make prototype): Inter font, Tailwind slate/blue/teal/amber
colors, a blue curved header on Home, large photo cards in the feed, compact cards in Search and Profile,
a photo hero with a status badge on Item Details, and a bottom bar with a raised round **+** button.
The Inter font files are in `app/src/main/res/font` (license: `licenses/Inter-OFL.txt`).

## Logo

The Returna logo is a location pin with a "return" arrow inside it, standing on a teal spot:
*the place where a lost item is found and returned*. It was designed as vectors in Figma
([Returna Brand](https://www.figma.com/design/yJcwA4Drx3Fg97kGwCPQZ4)) and exported as Android vector drawables:

- `res/drawable/ic_launcher_foreground.xml` + `ic_launcher_background.xml` → adaptive app icon
- `res/drawable/ic_returna_mark.xml` (color) and `ic_returna_mark_white.xml` → logo inside the app

## Compose components used (beyond the basics)

| Component | Screen / file |
|---|---|
| Photo Picker (`PickVisualMedia`) + Coil `AsyncImage` | Report, cards, Item Details |
| Full-screen photo viewer: `Dialog` + `detectTransformGestures` (pinch zoom) + double-tap | Item Details |
| Raised round `FloatingActionButton` inside a custom `NavigationBar` | App shell |
| `NavigationBar` + `BadgedBox` / `Badge` (unread count) | App shell |
| `HorizontalPager` + animated page dots | Onboarding |
| `SingleChoiceSegmentedButtonRow` / `SegmentedButton` styled as pill toggles (`ReturnaToggle`) | Sign in, Search, Report |
| `FilterChip` (quick filters, category pills) | Home, Search |
| `DockedSearchBar` + `SearchBarDefaults.InputField` | Search |
| `PullToRefreshBox` | Home, Messages |
| `ModalBottomSheet` + `RadioButton` (`selectable`) | Search (sort), Profile (settings) |
| `ExposedDropdownMenuBox` | Report (category) |
| `DatePickerDialog` + `DatePicker` with `SelectableDates` | Report |
| `PrimaryScrollableTabRow` + `Tab` | Profile (Active Posts / History) |
| `SwipeToDismissBox` (swipe to delete) | Alerts |
| Password field with `PasswordVisualTransformation`, `KeyboardOptions`, `KeyboardActions` | Sign in |
| Custom drawing: dashed upload box (`drawBehind` + `PathEffect`), gradient overlay (`Brush`) | Report, Item Details |
| `AlertDialog`, `SnackbarHost`, `ListItem`, `Switch`, `HorizontalDivider` | Item Details, Profile, app shell |
| `AnimatedVisibility`, `animateDpAsState`, `animateColorAsState`, `Modifier.animateItem()` | Shell, Onboarding, Sign in, lists |

## Try these flows (use two accounts, e.g. two phones or a phone + emulator)
- **Sign up / Sign in:** create an account with name, email and password. You stay signed in after closing the app.
- **Report:** tap the round **+** → fill the form, add a photo → *Post*. It appears for every student.
- **Match alert:** account A posts a *lost* item; account B posts a *found* item in the same category → both get a “Possible match” alert.
- **Chat:** open the other person’s post → *Contact* → send a message. The other phone sees it within a few seconds and gets an alert. All chats are listed under **Profile › Messages**.
- **Recover:** open your own post → *Mark as recovered* → it moves to Profile › History and your reputation goes up.
- **Alerts:** tap to open, swipe left to delete, *Mark all read* clears the badge.
- **Settings:** Profile › ⚙ → dark mode, change your display name, sign out.
