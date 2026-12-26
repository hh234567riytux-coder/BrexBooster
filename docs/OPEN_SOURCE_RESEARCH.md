# Open-source design research

Research reviewed on 2026-12-26:

- [WaffleBoost](https://github.com/WafflingNinja/waffleboost): public Android game-booster repository under MIT. Its documented workflow demonstrates game selection, a start-boost/launch action, explicit profiles, and restoring changed settings. Brex Booster adapts the interaction pattern but does not copy source code or the project's tweak catalog.
- [Freezer](https://github.com/Samantha-fd/Freezer): public Shizuku/Compose app under MIT. Its documentation distinguishes package suspension from process termination and explicitly avoids claiming measured battery savings. Brex Booster adopts explicit app selection, user confirmation, and a visible restore list, with its own code and a narrower package policy.
- [Hail](https://github.com/aistra0528/Hail): public app-management project under GPL-3.0-or-later. Its documentation distinguishes force-stop, disable, hide, and suspend, and notes that suspension does not itself prevent background execution. Brex Booster uses this distinction in its UI and reports operations truthfully.

No complete repository or substantial source file was reproduced. The implementation in Brex Booster is original. If any third-party source code is copied in the future, its license terms and attribution must be reviewed and complied with before integration.
