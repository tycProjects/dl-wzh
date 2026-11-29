package com.faris.island.system;

import android.os.Bundle;

// Implemented by IslandShellUserService, which Shizuku starts in its own shell-uid process.
interface IIslandShellService {
    // Keys in the returned Bundle: stdout, stderr, hasExit, exitCode, timedOut, cancelled, truncated, error.
    Bundle execute(String command, int maxChars, int timeoutSeconds);

    // Oneway: the caller never blocks while the service kills running commands.
    oneway void cancelAll();
}
