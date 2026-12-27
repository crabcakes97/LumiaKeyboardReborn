package com.cronch.wpkeyboard

fun main() {
    var checks = 0
    fun checkRoute(wantedGpu: Boolean, gpu: () -> String?, expected: String?, expectedGpu: Int, expectedCpu: Int) {
        var g = 0; var c = 0
        val result = whisperGpuOrCpu(wantedGpu, { g++; gpu() }, { c++; "CPU" })
        check(result == expected); check(g == expectedGpu); check(c == expectedCpu); checks += 3
    }
    checkRoute(false, { error("must not load GPU") }, "CPU", 0, 1)
    checkRoute(true, { "GPU" }, "GPU", 1, 0)
    checkRoute(true, { "" }, "", 1, 0)
    checkRoute(true, { null }, "CPU", 1, 1)
    checkRoute(true, { throw IllegalStateException("worker dead") }, "CPU", 1, 1)
    checkRoute(true, { throw java.util.concurrent.TimeoutException() }, "CPU", 1, 1)
    checkRoute(true, { throw UnsatisfiedLinkError() }, "CPU", 1, 1)
    check(whisperGpuOrCpu<String>(true, { null }, { null }) == null); checks++
    println("PASS: $checks GPU preference, silence, exception, linkage, timeout and fallback checks")
}
