package io.github.jpvanacor.autoclicker;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertTrue;

import java.util.List;

import org.junit.Test;

public class SetupTest {
    @Test
    public void targetsSurviveStorage() {
        Setup s = new Setup();
        s.targets.add(new Setup.Target(540, 1200));
        Setup.Target hold = new Setup.Target(100, 200);
        hold.holdMs = 1_500;
        hold.waitMs = 2_000;
        s.targets.add(hold);

        List<Setup.Target> back = Setup.decodeTargets(s.encodeTargets());
        assertEquals(2, back.size());
        assertEquals(540, back.get(0).x);
        assertEquals(1200, back.get(0).y);
        assertFalse(back.get(0).isHold());
        assertFalse(back.get(0).hasOwnWait());
        assertEquals(1_500, back.get(1).holdMs);
        assertEquals(2_000, back.get(1).waitMs);
    }

    @Test
    public void damagedStorageIsSkippedNotFatal() {
        assertTrue(Setup.decodeTargets(null).isEmpty());
        assertTrue(Setup.decodeTargets("").isEmpty());
        List<Setup.Target> t = Setup.decodeTargets("1,2;garbage;x,y;3,4,999999,-7");
        assertEquals(2, t.size());
        assertEquals(Durations.LONGEST_HOLD_MS, t.get(1).holdMs);
        assertEquals(-1, t.get(1).waitMs);
    }

    @Test
    public void keepsAtMostTheLimit() {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < Setup.MAX_TARGETS + 5; i++) {
            b.append(i).append(',').append(i).append(';');
        }
        assertEquals(Setup.MAX_TARGETS, Setup.decodeTargets(b.toString()).size());
    }

    @Test
    public void copiesAreIndependent() {
        Setup s = new Setup();
        s.targets.add(new Setup.Target(1, 2));
        Setup c = s.copy();
        c.targets.get(0).x = 99;
        c.waitMs = 5;
        assertEquals(1, s.targets.get(0).x);
        assertEquals(100, s.waitMs);
        assertNotSame(s.targets.get(0), c.targets.get(0));
    }
}
