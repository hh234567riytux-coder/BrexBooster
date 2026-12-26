# UI animation and feature behavior

## Navigation

The dashboard uses four destinations: Home, Freeze, Boost, and Features. Page changes use short fade/slide transitions. Cards use `animateContentSize`; the hero banner uses a slow low-amplitude pulse; RAM metrics animate their progress bar; app selection rows animate their container color; feature details expand/collapse with `AnimatedVisibility`. These effects are deliberately low-frequency and remain UI-only.

## Stable Ping Monitor

The monitor uses `ConnectivityManager.registerDefaultNetworkCallback` and listens for network availability, loss, and capability changes. It reports network transport (Wi-Fi/mobile/VPN/ethernet), internet capability, Android's validated-network flag, metered state, and route transitions. It does not send traffic, run ICMP, alter DNS, change routing, or interact with the game client. Therefore it should be described as a network stability monitor and not a ping optimizer.

The feature is disabled by default. When enabled, callbacks are registered only while the Activity is started. Disabling the feature unregisters the callback.

## Thermal Guard

The toggle controls only Brex Booster's own Android thermal-status listener. Android and manufacturer thermal policies are outside the app's control and remain enforced whether the monitor is enabled or disabled.

## UI state

Network and thermal feature preferences are stored locally with Android SharedPreferences. No account, network request, or analytics is required.
