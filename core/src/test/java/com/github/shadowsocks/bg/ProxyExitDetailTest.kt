package com.github.shadowsocks.bg

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ProxyExitDetailTest {

    @Test fun nothingPrintedGivesNoDetail() {
        assertNull(ProxyExitDetail.from(emptyList()))
        assertNull(ProxyExitDetail.from(listOf("", "note: run with `RUST_BACKTRACE=1`")))
    }

    @Test fun aPanicGivesTheFileLineAndMessage() {
        assertEquals("panic local.rs:42 failed to bind", ProxyExitDetail.from(listOf(
            "thread 'main' (123) panicked at /x/.cargo/registry/src/local.rs:42:9:",
            "failed to bind",
            "note: run with `RUST_BACKTRACE=1` environment variable to display a backtrace",
        )))
    }

    @Test fun anErrorLineComesFirstAndColoursAreRemoved() {
        assertEquals("ERROR address in use | exiting", ProxyExitDetail.from(listOf(
            "starting", "\u001B[31mERROR\u001B[0m address in use", "exiting",
        )))
    }

    @Test fun otherwiseTheLastTwoLinesAreUsed() {
        assertEquals("two | three", ProxyExitDetail.from(listOf("one", "two", "three")))
    }

    @Test fun hostNamesAreRemovedButFileNamesStay() {
        assertEquals("error: cannot reach <host> from config.json", ProxyExitDetail.from(listOf(
            "error: cannot reach sg1.example.com:8388 from config.json",
        )))
    }

    @Test fun quotedTextAndPasswordsNeverGetThrough() {
        assertEquals("""error: <hidden>: <hidden>,""", ProxyExitDetail.from(listOf("""error: "password": "Ab3xyz",""")))
        assertEquals("error: password=<hidden> rejected", ProxyExitDetail.from(listOf("error: password=Ab3xyz rejected")))
        assertEquals("error: key: <hidden>", ProxyExitDetail.from(listOf("error: key: 'Ab3xyz'")))
        assertEquals("error: invalid type: string <hidden>", ProxyExitDetail.from(listOf("""error: invalid type: string "Ab3 xyz""")))
        assertEquals("panic a.rs:1 bad <hidden>", ProxyExitDetail.from(listOf("""thread 'm' panicked at src/a.rs:1:2: bad "Ab3xyz"""")))
    }

    @Test fun countryDomainsThatLookLikeFilesAreRemoved() {
        assertEquals("error: <host> <host> <host>", ProxyExitDetail.from(listOf("error: example.rs sg1.example.so:443 a.b.example.rs")))
        assertEquals("error: libssl.so from acl/bypass.acl", ProxyExitDetail.from(listOf("error: libssl.so from acl/bypass.acl")))
    }

    @Test fun theTimeStampAndModuleAreDropped() {
        assertEquals("ERROR bind failed", ProxyExitDetail.from(listOf("2026-12-24T10:00:00.123456Z ERROR shadowsocks_service::local: bind failed")))
        assertEquals("ERROR bind failed", ProxyExitDetail.from(listOf("2026-12-24 10:00:00 ERROR [shadowsocks::local] bind failed")))
    }
}
