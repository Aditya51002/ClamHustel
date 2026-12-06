package com.example.clamhustel.feature.focus.domain

fun shouldBlock(
    pkg: String,
    blockedPackages: List<String>,
    allowlist: List<String>
): Boolean {
    if (allowlist.contains(pkg)) return false
    return blockedPackages.contains(pkg)
}
