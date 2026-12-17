package br.thexerex;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.*;
import net.minecraft.sounds.SoundSource;
import net.minecraftforge.registries.ForgeRegistries;
import static br.thexerex.OriginRules.*;
import static br.thexerex.Origins.text;
import static br.thexerex.Investigation.has;

final class OriginScreen extends Screen {
    private final Origins.View view;
    private final int[] pages;
    private int first,page;
    private static final int GOLD=0xffefbe76, PAPER=0xfff2e8d8;
    private static final String[] TITLES={"title","lab","west","east","secret","desk","core","confirm","sector"};

    static void show(Origins.View v) {
        var mc=Minecraft.getInstance();
        if (mc.player!=null && mc.player.isAlive() && v.mode()>=0 && v.mode()<TITLES.length &&
                (mc.screen==null || mc.screen instanceof OriginScreen || mc.screen instanceof CaseScreen))
            mc.setScreen(new OriginScreen(v));
    }

    private static SimpleSoundInstance ambience;
    static void stopAmbience() {
        if (ambience!=null) Minecraft.getInstance().getSoundManager().stop(ambience);
        ambience=null;
    }

    static void echo(Origins.Echo e) {
        var mc=Minecraft.getInstance();
        if (mc.player==null || !mc.player.isAlive()) return;
        if (e.page()>=0 && e.page()<COUNT && Settings.ORIGIN_NEWS.get())
            mc.player.displayClientMessage(text("title."+e.page()),true);
        if (e.sound()<0 || e.sound()>=SOUNDS.length || VoicePlayer.playing()) return;
        if (Settings.ORIGIN_FX.get() && (e.sound()==2 || e.sound()==8)) ClientEffects.dim();
        var sound=ForgeRegistries.SOUND_EVENTS.getValue(TheXerex.id("origin_"+SOUNDS[e.sound()]));
        float volume=(float)(Settings.VOLUME.get()*Settings.ORIGIN_VOLUME.get());
        if (sound!=null && volume>0) {
            stopAmbience();
            ambience=new SimpleSoundInstance(sound,SoundSource.AMBIENT,volume,1,mc.player.getRandom(),e.at());
            mc.getSoundManager().play(ambience);
        }
    }

    OriginScreen(Origins.View v) {
        super(text(TITLES[v.mode()]));
        view=v;
        page=v.page();
        pages=java.util.stream.IntStream.range(0,COUNT).filter(i->has(v.pages(),i)).toArray();
    }

    private Button button(Component label,int x,int y,int w,Runnable action) {
        return addRenderableWidget(Button.builder(label,b->action.run()).bounds(width/2-144+x,height/2+y,w,20).build());
    }
    private void reply(int action) {
        onClose();
        TheXerex.CHANNEL.sendToServer(new Origins.Reply(view.ticket(),action));
    }
    private void select(int n) { page=n; rebuildWidgets(); }
    private void option(String key,int n,int y) { button(text(key),48,y,192,()->reply(n)); }

    @Override protected void init() {
        button(CommonComponents.GUI_DONE,230,77,58,this::onClose);
        switch(view.mode()) {
            case 0 -> {
                if (page!=-1) { button(text("no"),0,77,80,()->select(-1)); return; }
                for (int i=0;i<8 && i+first<pages.length;i++) {
                    int id=pages[i+first];
                    button(text("title."+id),146*(i%2),-64+22*(i/2),142,()->select(id));
                }
                if (first>0) button(Component.literal("<"),0,25,25,()->{ first-=8; rebuildWidgets(); });
                if (first+8<pages.length) button(Component.literal(">"),28,25,25,()->{ first+=8; rebuildWidgets(); });
                button(text("history"),122,25,166,()->select(-2));
                if (has(view.pages(),9)) button(text("sector"),0,77,180,()->reply(1));
            }
            case MAP -> button(text("next"),0,77,150,()->reply(1));
            case LAB,SECRET -> {
                var input=addRenderableWidget(new EditBox(font,width/2-50,height/2-25,100,20,getTitle()));
                input.setMaxLength(3);
                input.setFilter(s->s.matches("[0-9]{0,3}"));
                setInitialFocus(input);
                button(text("yes"),68,10,152,()->{
                    if (input.getValue().length()==3) reply(Integer.parseInt(input.getValue()));
                });
            }
            case WEST,EAST,DESK -> {
                option(view.mode()==WEST?"trust":view.mode()==EAST?"aid":"solo",1,-8);
                option(view.mode()==WEST?"cut":view.mode()==EAST?"leave":"pair",2,18);
            }
            case CORE -> {
                for (int i=0;i<4;i++) {
                    int n=i+1;
                    boolean ok=allowed(view.pages(),view.choice(),i);
                    button(text(ok?VERBS[i]:"unread"),48,-66+23*i,192,()->reply(n)).active=ok;
                }
                option("abort",5,38);
            }
            case CONFIRM -> option("yes",1,35);
        }
    }
    private Component decisions(int c) {
        return text((c&3)==0?"unread":(c&1)!=0?"trust":"cut").copy().append(" / ")
                .append(text((c&12)==0?"unread":(c&4)!=0?"aid":"leave"));
    }
    @Override public void render(GuiGraphics g,int mx,int my,float delta) {
        renderBackground(g);
        int x=width/2-144,y=height/2;
        g.fill(x-8,y-105,x+296,y+104,0xf5111419);
        g.fill(x-8,y-105,x+296,y-103,0xffc36944);
        var heading=getTitle().copy();
        if (view.mode()==0) {
            if (page==-1) {
                heading.append("   ·   "+view.day()+"/10   ·   "+(pages.length+Integer.bitCount(view.personal()))+"/45");
                g.drawWordWrap(font,text("hint"+hint(view.day(),view.pages())),x,y+50,288,PAPER);
            } else if (page==-2) {
                heading=text("history").copy();
                int goals=badges(view.personal(),view.pages());
                g.drawString(font,decisions(view.choice()),x,y-71,GOLD);
                for (int i=0;i<GOALS.length;i++) {
                    if (!has(goals,i)) continue;
                    var label=Component.translatable("thexerex.badge."+(i+6));
                    if (i>=6 && i<=9) label.append(" · ").append(decisions(view.history()>>((i-6)*4)&15));
                    g.drawString(font,font.plainSubstrByWidth(label.getString(),288),x,y-58+i*12,view.last()==i-5 && i>=6?GOLD:PAPER);
                }
            } else {
                heading=text("title."+page).copy();
                g.drawWordWrap(font,text("text."+page),x+8,y-53,272,PAPER);
            }
        } else if (view.mode()==MAP) {
            g.drawCenteredString(font,view.at().toShortString(),width/2,y-35,GOLD);
            g.drawWordWrap(font,text("hint3"),x+6,y,276,PAPER);
        } else if (view.mode()==CONFIRM && page>=0 && page<4) {
            g.drawCenteredString(font,text(VERBS[page]),width/2,y-57,GOLD);
            g.drawWordWrap(font,text("warning"),x+8,y-32,272,PAPER);
        } else if (view.mode()==DESK || view.mode()==WEST || view.mode()==EAST)
            g.drawCenteredString(font,decisions(view.choice()),width/2,y-44,PAPER);
        g.drawCenteredString(font,heading,width/2,y-91,GOLD);
        super.render(g,mx,my,delta);
    }
    @Override public boolean isPauseScreen() { return false; }
}
