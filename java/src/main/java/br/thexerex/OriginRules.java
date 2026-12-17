package br.thexerex;

import net.minecraft.core.BlockPos;
import static br.thexerex.Investigation.has;

// One new bank of 24 entries, independent of the immutable 21-bit V1 archive.
final class OriginRules {
    static final int COUNT=24;
    static final int[] RELICS={0,9,16,17,12,14};
    static final String[] ITEMS={"memory","origins_key","zero","core","last_note","seal"};
    static final String[] GOALS={"complex","complete","zero","keeper","origin","trial","freedom","contain","corruption","truth","futures"};
    static final String[] SOUNDS={"vault","pulse","shutter","memory","dial","trial","release","contain","collapse","return"};
    static final String[] VERBS={"break","seal","feed","truth"};
    static final int LAB=1,WEST=2,EAST=3,SECRET=4,DESK=5,CORE=6,CONFIRM=7,MAP=8;

    static int chapters(int day) { return (1<<Math.max(0,Math.min(5,day-5)))-1; }

    static int choose(int choices,int room,int value) {
        if (value!=1 && value!=2) return choices;
        return room==WEST ? (choices&12)|value : room==EAST ? (choices&3)|(value<<2) : choices;
    }

    static boolean ready(int day,int pages,int choices) {
        return day>=10 && (pages&0x3e00)==0x3e00 && (choices==5 || choices==6 || choices==9 || choices==10);
    }

    static boolean allowed(int pages,int choices,int ending) {
        if (!ready(10,pages,choices) || !has(pages,17)) return false;
        return switch (ending) {
            case 0 -> choices==5;
            case 1 -> has(pages,14);
            case 2 -> true;
            case 3 -> choices==5 && (pages&0x180e0)==0x180e0;
            default -> false;
        };
    }

    static int log(int history,int ending,int choice) {
        int shift=ending*4;
        return (history&~(15<<shift)) | (choice<<shift);
    }

    static int badges(int old,int pages) {
        int out=0;
        int[] flags={10,-1,16,12,18,19,20,21,22,23};
        for (int i=0;i<flags.length;i++) if (flags[i]>=0 && has(pages,flags[i])) out|=1<<i;
        if ((old&0x1fffff)==0x1fffff && (pages&0xfffff)==0xfffff) out|=2;
        if ((pages&0xf00000)==0xf00000) out|=1024;
        return out;
    }

    static int hint(int day,int pages) {
        return day<6?0:day<8?1:!has(pages,9)?2:!has(pages,10)?3:!has(pages,12)||!has(pages,13)?4:5;
    }

    static BlockPos sector(BlockPos at,int index) {
        // Expanding square spiral, with no chunk reads.
        int x=0,z=0,dx=1,dz=0;
        for (int i=0;i<index;i++) {
            x+=dx; z+=dz;
            if (x==z || x>0 && x==1-z || x<0 && x==-z) { int prev=dx; dx=-dz; dz=prev; }
        }
        return new BlockPos((Math.floorDiv(at.getX()-8,640)+x)*640+328,-48,
                (Math.floorDiv(at.getZ()-8,640)+z)*640+328);
    }
}
