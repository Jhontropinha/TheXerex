package br.thexerex;

import java.util.stream.IntStream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.*;
import net.minecraft.sounds.SoundSource;
import net.minecraftforge.registries.ForgeRegistries;
import static br.thexerex.Investigation.*;

final class CaseScreen extends Screen {
    private final int[] found;
    private final BlockPos at;
    private final int bits;
    private final boolean sharing;
    private int page,first;
    private EditBox input;

    CaseScreen(Update s) {
        super(text("file"));
        bits=s.bits();
        sharing=s.sharing();
        found=IntStream.range(0,ENTRIES).filter(i -> has(bits|s.shared(),i)).toArray();
        page=s.page();
        at=s.at();
    }

    static void receive(Update s) {
        var mc=Minecraft.getInstance();
        if (mc.player==null || !mc.player.isAlive()) return;
        if (s.sound()>=0 && !VoicePlayer.playing()) {
            int cue=s.sound()%6;
            if (s.sound()>=6 && Settings.STORY_VISUAL.get()) ClientEffects.dim();
            String key=cue<4 ? Ruins.NAMES[cue] : cue==4 ? "paper" : "lock";
            var sound=ForgeRegistries.SOUND_EVENTS.getValue(TheXerex.id("case_"+key));
            float volume=(float)(Settings.VOLUME.get()*Settings.STORY_VOLUME.get());
            if (sound!=null && volume>0) mc.getSoundManager().play(new SimpleSoundInstance(sound,
                    SoundSource.AMBIENT,volume,1,mc.player.getRandom(),s.at()));
        }
        if (s.news()>=0 && Settings.STORY_NEWS.get())
            mc.player.displayClientMessage(s.news()>=ENTRIES ? Component.translatable("thexerex.badge."+(s.news()-ENTRIES))
                    : text("title."+s.news()),true);
        if (s.page()!=NO_SCREEN && (mc.screen==null || mc.screen instanceof CaseScreen))
            mc.setScreen(new CaseScreen(s));
    }

    private void add(Component label,int x,int y,int w,Runnable click) {
        addRenderableWidget(Button.builder(label,b->click.run()).bounds(x,y,w,20).build());
    }
    private void select(int next) { page=next; rebuildWidgets(); }
    @Override protected void init() {
        int x=width/2-144, y=height/2-62;
        if (page==ARCHIVE) {
            add(Component.literal("Origins"),x+207,y-25,80,()->{
                TheXerex.CHANNEL.sendToServer(new Request(ORIGINS,BlockPos.ZERO,"")); onClose();
            });
            for (int i=0;i<10 && first+i<found.length;i++) {
                int id=found[first+i];
                add(has(bits,id)?text("title."+id):Component.literal("+ ").append(text("title."+id)),x+i%2*146,y+i/2*22,142,()->select(id));
            }
            if (first>0) add(Component.literal("<"),x,y+116,24,()->{first-=10; rebuildWidgets();});
            if (first+10<found.length) add(Component.literal(">"),x+26,y+116,24,()->{first+=10; rebuildWidgets();});
            if (has(bits,10)) add(text("scan"),x+54,y+116,116,()->{
                TheXerex.CHANNEL.sendToServer(new Request(SCAN,BlockPos.ZERO,"")); onClose();
            });
            if (sharing) add(text("listen"),x+174,y+116,56,()->{
                TheXerex.CHANNEL.sendToServer(new Request(LISTEN,BlockPos.ZERO,"")); onClose();
            });
            add(CommonComponents.GUI_DONE,x+232,y+116,56,this::onClose);
        } else {
            if (page>=ENTRIES) {
                input=addRenderableWidget(new EditBox(font,x+94,y+42,100,20,text("code")));
                input.setMaxLength(3);
                input.setFilter(s->s.matches("[0-9]{0,3}"));
                setInitialFocus(input);
                add(text("accept"),x+72,y+70,144,()->{
                    if (input.getValue().length()==3) {
                        TheXerex.CHANNEL.sendToServer(new Request(page-ENTRIES,at,input.getValue()));
                        onClose();
                    }
                });
            }
            if (sharing && Relay.note(bits,page)!=0) add(text("offer"),x+46,y+90,196,()->{
                TheXerex.CHANNEL.sendToServer(new Request(OFFER,BlockPos.ZERO,Integer.toString(page))); onClose();
            });
            add(text("back"),x,y+116,148,()->select(ARCHIVE));
            add(CommonComponents.GUI_DONE,x+154,y+116,134,this::onClose);
        }
    }

    @Override public boolean isPauseScreen() { return false; }
    @Override public void render(GuiGraphics g,int mx,int my,float delta) {
        renderBackground(g);
        int x=width/2,y=height/2;
        g.fill(x-152,y-94,x+152,y+86,0xf4151317);
        g.fill(x-152,y-94,x+152,y-92,0xffbc4837);
        var head=page==ARCHIVE ? title.copy().append("    "+Integer.bitCount(bits)+"/"+ENTRIES+"   +"+(found.length-Integer.bitCount(bits)))
                : text(page<ENTRIES?"title."+page:"panel"+(page-ENTRIES));
        if (page>=0 && page<ENTRIES && !has(bits,page)) head=Component.literal("+ ").append(head);
        g.drawCenteredString(font,head,page==ARCHIVE?x-42:x,y-82,0xffc297);
        if (page==ARCHIVE && found.length==0 || page>=0) {
            Component detail=text(page==ARCHIVE?"start":page>=ENTRIES?"code":"text."+page);
            g.drawWordWrap(font,detail,x-132,y-54,264,0xffebd9c3);
        }
        super.render(g,mx,my,delta);
    }
}
