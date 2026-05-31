package com.retune432.app.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests for the pure (non-Android) logic in [AudioConverter]:
 * extension parsing, the supported-format check, and the 432/440 pitch ratio.
 * The Context/Uri/FFmpeg paths are intentionally not exercised here.
 */
class AudioConverterTest {

    @Test
    fun ratio_shifts_a440_down_to_a432() {
        assertEquals(432.0 / 440.0, AudioConverter.RATIO, 0.0)
        // ~31.77 cents down: ratio is just under 1.0
        assertTrue(AudioConverter.RATIO < 1.0)
        assertEquals(0.98181, AudioConverter.RATIO, 1e-5)
    }

    @Test
    fun getExtension_returns_lowercased_suffix() {
        assertEquals("mp3", AudioConverter.getExtension("song.mp3"))
        assertEquals("flac", AudioConverter.getExtension("My Track.FLAC"))
        assertEquals("m4a", AudioConverter.getExtension("a.b.c.M4A"))
    }

    @Test
    fun getExtension_handles_no_dot_and_trailing_dot() {
        assertEquals("", AudioConverter.getExtension("noextension"))
        assertEquals("", AudioConverter.getExtension("trailing."))
        assertEquals("", AudioConverter.getExtension(""))
    }

    @Test
    fun getExtension_handles_dotfiles() {
        // ".flac" has no name before the dot, so substringAfterLast yields "flac"
        assertEquals("flac", AudioConverter.getExtension(".flac"))
    }

    @Test
    fun isSupported_accepts_every_declared_format_case_insensitively() {
        for (ext in AudioConverter.SUPPORTED_EXTENSIONS) {
            assertTrue(ext, AudioConverter.isSupported("track.$ext"))
            assertTrue(ext, AudioConverter.isSupported("TRACK.${ext.uppercase()}"))
        }
    }

    @Test
    fun isSupported_rejects_unknown_and_extensionless() {
        assertFalse(AudioConverter.isSupported("video.mp4"))
        assertFalse(AudioConverter.isSupported("doc.txt"))
        assertFalse(AudioConverter.isSupported("README"))
        assertFalse(AudioConverter.isSupported(""))
    }

    @Test
    fun supported_extensions_are_lowercase_and_nonempty() {
        assertTrue(AudioConverter.SUPPORTED_EXTENSIONS.isNotEmpty())
        for (ext in AudioConverter.SUPPORTED_EXTENSIONS) {
            assertEquals(ext, ext.lowercase())
        }
    }
}
