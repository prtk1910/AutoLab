package org.openpmca.autolab;

public class PupilTest {
    public static void main(String[] args) {
        assert Pupil.find(new byte[3],320,240,1,0) == null;
        for (int stride = 1; stride <= 2; stride++) {
            byte[] frame = new byte[320*240*stride];
            java.util.Arrays.fill(frame,(byte)160);
            assert Pupil.find(frame,320,240,stride,0) == null;
            for (int y=0;y<240;y++) for (int x=0;x<320;x++)
                if ((x-137)*(x-137)+(y-144)*(y-144)<81) frame[(y*320+x)*stride]=20;
            Pupil p = Pupil.find(frame,320,240,stride,0);
            assert p != null && Math.abs(p.x-137)<6 && Math.abs(p.y-144)<6;
        }
        System.out.println("Pupil checks passed");
    }
}
