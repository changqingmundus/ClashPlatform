package com.reid.clash

interface Platform {
    val name: String
}

expect fun getPlatform(): Platform
