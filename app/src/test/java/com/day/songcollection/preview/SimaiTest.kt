package com.day.songcollection.preview

import org.junit.Assert.*
import org.junit.Test

class SimaiTest {
    @Test fun frameTimeRemainsContinuousAcrossCoarsePlayerSamples() {
        val clock = PreviewClock()
        clock.reset(0, 0, 1f)
        clock.sync(92, 100_000_000, 1f)
        assertEquals(100.0, clock.at(100_000_000), .001)
        for (i in 1..12) {
            val now = 100_000_000L + i * 8_333_333L
            assertTrue(clock.at(now) - clock.at(now - 8_333_333L) in 7.0..9.0)
        }
        clock.reset(40, 200_000_000)
        assertEquals(40.0, clock.at(500_000_000), .001)
        clock.reset(40, 500_000_000, 1.5f)
        assertEquals(190.0, clock.at(600_000_000), .001)
    }
    @Test fun previewApproachMatchesWebSpeedAndChartMultipliers() {
        assertEquals(625.0, approachMs(6f, 1.0), .001)
        assertEquals(1250.0, approachMs(3f, 0.0), .001)
        assertEquals(6250.0, approachMs(6f, -.1), .001)
        assertEquals(62.5, approachMs(6f, 10.0), .001)
    }

    @Test fun cueMixSurvivesBufferBoundariesAndRandomAccess() {
        val mixer = CueMixer(listOf(SoundEvent(1,setOf(Cue.Hold),7),SoundEvent(2,setOf(Cue.Tap),2),
            SoundEvent(3,setOf(Cue.Tap,Cue.Answer),3)),mapOf(Cue.Hold to shortArrayOf(2,4),
            Cue.Tap to shortArrayOf(10,20), Cue.Answer to shortArrayOf(100)),1000)
        val out = FloatArray(8); mixer.mix(0,8,out,.5f,1f)
        assertArrayEquals(floatArrayOf(0f,2f,14f,82f,24f,2f,4f,0f),out,0f)
        val chunk = FloatArray(3); mixer.mix(3,3,chunk,.5f,1f)
        assertArrayEquals(out.copyOfRange(3,6),chunk,0f)
    }
    @Test fun wifiTailSpansBothNeighboursForEveryRotation() {
        val geometry = SlideGeometry(emptyMap())
        for (start in 1..8) {
            val end = (start + 3) % 8 + 1
            val bars = geometry.bars(Leg("w", start, end, null))
            val tail = bars.size - 8
            fun near(i: Int, key: Int) = kotlin.math.hypot(bars[tail+i]-x(key), bars[tail+i+1]-y(key)) < .08f
            val left = (end+6)%8+1; val right = end%8+1
            assertTrue("central tip from $start", near(2,end))
            assertTrue("outer tips from $start", (near(0,left) && near(6,right)) || (near(0,right) && near(6,left)))
        }
    }
    @Test fun sourceLinesFollowSelectedChartAcrossTempoChangesAndComments() {
        val chart = Simai.parseChart("&first=0.25\n&inote_2=(120){4}1,, || ,\n(240){8}2,3,\n4,E\n&inote_3=(240)8,E", 2)
        assertEquals(listOf("BPM 120 | 1/4", "BPM 240 | 1/8"), chart.lines.mapNotNull { it.marker })
        assertEquals("|| ,", chart.lines.single { it.comment != null }.comment)
        val chunks = chart.lines.flatMap { it.chunks }
        assertEquals(listOf("1,", ",", "2,", "3,", "4,", "E"), chunks.map { it.text })
        assertEquals(listOf(250.0, 750.0, 1250.0, 1375.0, 1500.0, 1625.0), chunks.map { it.time })
    }

    @Test fun simultaneousHitsShareOneAnswerAndHeadlessSlideOnlySoundsOnLaunch() {
        val notes = Simai.parse("&inote_5=(120){4}1/2x/3b,4!-8[4:1]>2[4:1]b,E", 5)
        val events = soundEvents(notes)
        assertEquals(listOf(0, 1000, 2000), events.map { it.time })
        assertEquals(setOf(Cue.Answer, Cue.Tap, Cue.Ex, Cue.Break, Cue.Cheer), events.first().cues)
        assertEquals(setOf(Cue.Slide, Cue.BreakSlide), events[1].cues)
        assertEquals(setOf(Cue.SlideCheer), events.last().cues)
    }
    @Test fun musicClockIncludesOffsetSubdivisionsAndTempoChanges() {
        val notes = Simai.parse("&first=0.125\r\n&inote_2=(120){4}1,Chf[#1.5],(240){8}3/`A1,4,E\r\n&inote_3=(90)8,E", 2)
        assertEquals(listOf(125.0, 625.0, 1125.0, 1126.0, 1250.0), notes.map { it.time })
        assertEquals(2125.0, notes[1].end, .001)
        assertEquals('C', notes[1].region)
    }
    @Test fun branchAndChainedDurationsUseIndependentClocks() {
        val note = Simai.parse("&inote_5=(120)1-5[4:1]>7[8:1]*V35[0.25##1.2]b,E", 5).single()
        assertEquals(listOf(500.0, 1000.0, 250.0), note.tracks.map { it.start })
        assertEquals(listOf(1000.0, 1250.0, 1450.0), note.tracks.map { it.end })
        assertEquals(3, note.tracks.last().legs.single().via)
        assertTrue(note.tracks.last().isBreak)
    }
}
