package com.brex.booster.permissions;

/** Narrow, typed interface exposed by the Shizuku UserService. */
interface IPrivilegedCommandService {
    String setGameMode(String packageName, String mode) = 1;
    String freezeUserApps(in String[] packageNames) = 2;
    String unfreezeUserApps(in String[] packageNames) = 3;
    void destroy() = 16777114;
}
