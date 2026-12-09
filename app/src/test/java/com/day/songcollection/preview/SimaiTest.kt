package com.day.songcollection.preview

import org.junit.Assert.*
import org.junit.Test

class SimaiTest {
    @Test fun everyPlaybackSpeedAdvancesEachFrameAcrossRepeatedHeadSamples() {
        for (hundredths in 10..200) {
            val speed = hundredths / 100f
            val clock = PreviewClock()
            clock.reset(0, 0L)
            clock.sync(0, 50_000_000L, speed)
            assertEquals(0.0, clock.at(95_000_000L), 0.0)
            clock.sync((100 * speed).toInt(), 100_000_000L, speed)
            var previous = clock.at(100_000_000L)
            for (wallMs in 110..2000 step 10) {
                if (wallMs % 50 == 0) {
                    val headMs = (wallMs / 100 * 100 * speed).toInt()
                    // Poll shortly after vsync but before its frame is drawn.
                    clock.sync(headMs, wallMs * 1_000_000L + 3_000_000L, speed)
                }
                val frame = clock.at(wallMs * 1_000_000L)
                assertEquals("speed=$speed, wallMs=$wallMs", 10.0 * speed, frame - previous, .001)
                previous = frame
            }
            assertEquals("speed=$speed", 2000.0 * speed, previous, 4.0)
        }
    }

    @Test fun stalledAudioHasBoundedDriftAndResumesWithoutRewinding() {
        val clock = PreviewClock()
        clock.reset(500, 0L)
        clock.sync(525, 50_000_000L, .5f)
        for (ms in 100..1000 step 50) clock.sync(525, ms * 1_000_000L, .5f)
        val stalled = clock.at(1_000_000_000L)
        assertTrue(stalled in 525.0..650.0)
        assertEquals(stalled, clock.at(1_500_000_000L), 0.0)
        clock.sync(550, 1_500_000_000L, .5f)
        assertEquals(stalled, clock.at(1_500_000_000L), 0.0)
        assertTrue(clock.at(1_516_000_000L) > stalled)
        clock.reset(100, 1_520_000_000L)
        assertEquals(100.0, clock.at(1_800_000_000L), 0.0)
    }

    @Test fun speedChangeBetweenHeadUpdatesKeepsTheCurrentPosition() {
        val clock = PreviewClock()
        clock.reset(100, 0L, 1f)
        clock.sync(150, 50_000_000L, 1f)
        clock.changeSpeed(100_000_000L, .5f)
        assertEquals(195.0, clock.at(95_000_000L), .001)
        assertEquals(200.0, clock.at(100_000_000L), .001)
        assertEquals(225.0, clock.at(150_000_000L), .001)
    }

    @Test fun healthyPlaybackKeepsNominalSpeedAcrossDelayedAndNoisyPolls() {
        for (hundredths in 10..200) {
            val speed = hundredths / 100f
            val clock = PreviewClock()
            clock.reset(0, 0, speed)
            for (tick in 1..1200) {
                val wallMs = tick * 200
                val now = wallMs * 1_000_000L
                // Skip two polls every ten seconds. Other samples include isolated outliers.
                if (tick % 50 !in 20..21) {
                    val lag = if (tick % 10 == 0) 90 else tick % 30
                    clock.sync(((wallMs - lag) * speed).toInt(), now, speed)
                }
                assertEquals("speed=$speed, tick=$tick", (wallMs + 16.0) * speed, clock.at(now + 16_000_000L), .001)
            }
        }
    }

    @Test fun sustainedDriftInEitherDirectionIsCorrectedWithoutAPositionJump() {
        for (offset in listOf(-100, 100)) {
            val clock = PreviewClock()
            clock.reset(0, 0, 1f)
            for (tick in 1..20) {
                val wallMs = tick * 200
                val now = wallMs * 1_000_000L
                val before = clock.at(now)
                clock.sync(wallMs + offset, now, 1f)
                assertEquals(before, clock.at(now), .001)
                val step = clock.at(now + 10_000_000L) - before
                if (tick < 3) assertEquals(10.0, step, .001)
                if (tick == 3) assertTrue((step - 10.0) * offset > 0)
                assertTrue(step in 9.39..10.61)
            }
            assertEquals(4000.0 + offset, clock.at(4_000_000_000L), 40.0)
        }
    }

    @Test fun seekingBackAndChangingSpeedWhileWaitingForAudioKeepsTheSeekTarget() {
        val clock = PreviewClock()
        clock.reset(9000, 0, 1f)
        clock.reset(300, 200_000_000L)
        clock.changeSpeed(220_000_000L, 1.5f)
        clock.sync(300, 240_000_000L, 1.5f)
        assertEquals(300.0, clock.at(260_000_000L), 0.0)
        clock.sync(315, 280_000_000L, 1.5f)
        assertEquals(345.0, clock.at(300_000_000L), .001)
    }

    @Test fun cappedRendererSkipsMissedDeadlinesWithoutABurst() {
        for (fps in listOf(60, 120)) {
            val interval = 1_000_000_000L / fps
            val due = 1_000_000_000L
            for (missed in listOf(1, 2, 5)) {
                val late = due + missed * interval - 100_000L
                assertEquals(due + (missed + 1) * interval, nextFrameDeadline(late, due, interval))
            }
        }
    }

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

    @Test fun slideTrackColorsDistinguishTapsBreakHeadsAndSimultaneousSlides() {
        val slides = Simai.parse("(120)1/6b-2[8:1],2/5v2[4:1],1-4[4:1]/2-5[4:1]b,3-6[4:1]*-7[4:1],4-7[4:1]/`5-8[4:1],E", null)
            .filter { it.tracks.isNotEmpty() }

        assertEquals(listOf(false, false, true, true, true, false, false), slides.map { it.simultaneousSlide })
        assertTrue(slides[0].simultaneous)
        assertTrue('b' in slides[0].flags)
        assertFalse(slides[0].tracks.single().isBreak)
        assertTrue(slides[3].tracks.single().isBreak)
    }
}
