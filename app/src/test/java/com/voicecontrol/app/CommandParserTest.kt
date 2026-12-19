package com.voicecontrol.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CommandParserTest {
    @Test fun systemActions() {
        assertEquals(Command.Home, CommandParser.parse("Go home"))
        assertEquals(Command.Back, CommandParser.parse("back."))
        assertEquals(Command.Screenshot, CommandParser.parse("take a screenshot"))
    }

    @Test fun argumentCommands() {
        assertEquals(Command.OpenApp("whatsapp"), CommandParser.parse("Open WhatsApp"))
        assertEquals(Command.Tap("settings"), CommandParser.parse("click settings"))
        assertEquals(Command.TapCenter, CommandParser.parse("tap center"))
        assertEquals(Command.TypeText("hello world"), CommandParser.parse("type hello world"))
        assertEquals(Command.Dial("9876543210"), CommandParser.parse("call 98765 43210"))
    }

    @Test fun playTapsTheTitle() {
        assertEquals(Command.Tap("shape of you"), CommandParser.parse("play Shape of You"))
    }

    @Test fun misheardPrefixesAndFillerWords() {
        assertEquals(Command.Tap("settings"), CommandParser.parse("tab settings"))
        assertEquals(Command.Tap("shape of you"), CommandParser.parse("click on the shape of you"))
        assertEquals(Command.ReadScreen, CommandParser.parse("read screen"))
    }

    @Test fun politePrefix() {
        assertEquals(Command.ScrollDown, CommandParser.parse("please scroll down"))
    }

    @Test fun unknownPhraseIsIgnored() {
        assertNull(CommandParser.parse("what a lovely day"))
        assertNull(CommandParser.parse(""))
    }
}
