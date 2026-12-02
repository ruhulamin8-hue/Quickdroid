# Dropwatch (Android)

Track products across Amazon, Flipkart, Myntra, Ajio, Croma and Reliance Digital, compare their prices, and get a notification when a price drops.

Kotlin, Jetpack Compose (Material 3), WorkManager. Minimum Android 8.0 (API 26).

> **Status:** this source was written without an Android build environment, so it has not been compiled or run on a device. Expect to fix a few small things on first sync (library versions, imports). The interactive preview you saw in chat shows the intended look and behaviour.

## Run it

1. Open this folder in Android Studio (Ladybug or newer). Let Gradle sync; it will offer to create the Gradle wrapper.
2. Run the `app` configuration on a device or emulator.
3. Allow notifications when asked.

With no backend configured the app uses a simulated market (`FakePriceSource`), so you will see prices move and drop alerts fire every few minutes of use. Prices refresh every 10 seconds while the app is open, and every 15 minutes in the background.

## Build the APK on GitHub

No Android Studio needed.

1. Create a new repository on GitHub (private is fine).
2. Upload this project to it, keeping the folder structure: either drag the unzipped files into the web page ("Add file" → "Upload files"), or push with git:
   ```
   git init && git add . && git commit -m "Dropwatch"
   git branch -M main
   git remote add origin https://github.com/<you>/<repo>.git
   git push -u origin main
   ```
   Make sure the hidden `.github` folder is included.
3. Open the **Actions** tab. The "Build APK" workflow starts on its own after the push; you can also start it with **Run workflow**. The first run takes a few minutes.
4. When it finishes, open the run and download **dropwatch-debug-apk** from the Artifacts section. Unzip it to get `app-debug.apk`.
5. Copy the APK to your phone and open it. Android will ask you to allow installs from that source.

This builds a **debug** APK, which is signed with a throwaway debug key. It installs fine for testing but can't be uploaded to Google Play. If the build fails, open the failed step in the run log; compile errors from the first-sync caveat above show up there.

## What is in here

| Path | Job |
|---|---|
| `data/PriceSource.kt` | The one place prices come from. `HttpPriceSource` calls your service, `FakePriceSource` simulates one. |
| `data/PriceEvaluator.kt` | Decides when to alert: target price crossed, or best price down 3% or more. |
| `data/WatchStore.kt` | On-device storage for the watchlist, last seen prices and alert history. |
| `work/PriceCheckWorker.kt` | Background checks (WorkManager, every 15 minutes, only with a network connection). |
| `work/Notifier.kt` | Notification channel and the alert notification. Tapping it opens that item. |
| `ui/` | Watchlist, item detail with store comparison and target editor, alerts list. |
| `MainActivity.kt` | Handles shared links (Share → Dropwatch from a store app) and notification taps. |

## Connect real prices

Set `PRICE_API_URL` in `app/build.gradle.kts` (`buildConfigField`) to your service's base URL, with no trailing slash. The app expects two endpoints.

**`GET /v1/quotes?ids=<id>,<id>`**

```json
{
  "quotes": [
    {
      "itemId": "sony-wh1000xm5",
      "prices": [
        { "store": "Amazon",   "price": 26990, "inStock": true,  "url": "https://..." },
        { "store": "Flipkart", "price": 25990, "inStock": true,  "url": "https://..." },
        { "store": "Croma",    "price": 26490, "inStock": false, "url": "https://..." }
      ]
    }
  ]
}
```

**`POST /v1/items`** with `{ "url": "<shared product link>" }` returns `{ "id": "...", "name": "..." }`.

Prices are whole rupees. `url` is the product page the Visit button opens.

### Where the service gets prices

There is no single public API that covers every store. Use each store's official programme (for example affiliate or partner product feeds and APIs) and respect their terms. Scraping store pages is usually against their terms and breaks often, so avoid building the product on it. The service also needs to map one product to its listing on each store; matching by model number or EAN/GTIN is the most reliable.

## Faster alerts (real-time push)

Android will not run periodic background work more often than every 15 minutes, so a drop can take that long to reach a phone that isn't open. For near real-time alerts:

1. Have your service check prices every minute or so and compare against each person's targets.
2. When a price drops, send an FCM data message such as `{ "itemId": "...", "itemName": "...", "store": "Flipkart", "from": "25990", "to": "24990", "kind": "DROP" }`.
3. Add Firebase Cloud Messaging to the app (`google-services.json`, the `com.google.gms.google-services` plugin and `com.google.firebase:firebase-messaging`) and handle the message:

```kotlin
class PriceMessagingService : FirebaseMessagingService() {
    override fun onMessageReceived(message: RemoteMessage) {
        val d = message.data
        Notifier.show(
            this,
            PriceAlert(
                id = UUID.randomUUID().toString(),
                itemId = d["itemId"] ?: return,
                itemName = d["itemName"] ?: return,
                kind = AlertKind.valueOf(d["kind"] ?: "DROP"),
                store = d["store"] ?: return,
                from = d["from"]?.toIntOrNull() ?: return,
                to = d["to"]?.toIntOrNull() ?: return,
                timestamp = System.currentTimeMillis(),
            ),
        )
    }
}
```

Register the service in `AndroidManifest.xml` with the `com.google.firebase.MESSAGING_EVENT` intent filter, and send each device's token to your service.

## Not built yet

- Price history chart (the preview has one). Add a `/v1/history` endpoint and draw it with Compose `Canvas`.
- Launcher icon and splash screen.
- Accounts and syncing a watchlist across devices.
