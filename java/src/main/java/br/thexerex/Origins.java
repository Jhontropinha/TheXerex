package br.thexerex;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.network.*;
import net.minecraftforge.registries.RegistryObject;
import static br.thexerex.Investigation.has;
import static br.thexerex.OriginRules.*;

final class Origins {
    static final String PAGES="originPages", CHOICE="originChoice", HISTORY="originHistory", LAST="originEnding";
    private static final List<RegistryObject<Item>> OBJECTS=java.util.stream.IntStream.range(0,ITEMS.length)
            .mapToObj(i->Investigation.ITEMS.<Item>register(ITEMS[i],()->new Relic(RELICS[i]))).toList();
    static void register() {
        for (var name:SOUNDS) TheXerex.recording("origin_"+name);
    }
    static Component text(String key) { return Component.translatable("thexerex.origins."+key); }
    static int pages(Player p) { return Progress.data(p).getInt(PAGES)&0xffffff; }
    static int choices(Player p) { return Progress.data(p).getInt(CHOICE)&15; }
    static long now(ServerPlayer p) { return p.level().getGameTime(); }
    static boolean occupied(ServerPlayer p) {
        var s=Party.session(p);
        return s.contains("trial") || s.getLong("sceneEnd")>now(p);
    }

    record View(int ticket,int mode,int page,int personal,int pages,int choice,int history,int last,int day,BlockPos at) {}
    record Reply(int ticket,int action) {
        static Reply decode(net.minecraft.network.FriendlyByteBuf b) {
            return b.readableBytes()==6 ? new Reply(b.readInt(),b.readUnsignedShort()) : new Reply(0,65535);
        }
    }
    record Echo(int sound,int page,BlockPos at) {}
    static void network() {
        var c=TheXerex.CHANNEL;
        c.messageBuilder(View.class,6,NetworkDirection.PLAY_TO_CLIENT)
            .encoder((v,b)->{
                b.writeInt(v.ticket).writeByte(v.mode).writeByte(v.page).writeInt(v.personal).writeInt(v.pages)
                    .writeByte(v.choice).writeInt(v.history).writeByte(v.last).writeByte(v.day);
                b.writeBlockPos(v.at);
            }).decoder(b->new View(b.readInt(),b.readByte(),b.readByte(),b.readInt(),b.readInt(),b.readByte(),
                    b.readInt(),b.readByte(),b.readByte(),b.readBlockPos()))
            .consumerMainThread((v,x)->OriginScreen.show(v)).add();
        c.messageBuilder(Reply.class,7,NetworkDirection.PLAY_TO_SERVER)
            .encoder((v,b)->b.writeInt(v.ticket).writeShort(v.action)).decoder(Reply::decode)
            .consumerMainThread((v,x)->reply(x.get().getSender(),v)).add();
        c.messageBuilder(Echo.class,8,NetworkDirection.PLAY_TO_CLIENT)
            .encoder((v,b)->{b.writeByte(v.sound).writeByte(v.page); b.writeBlockPos(v.at);})
            .decoder(b->new Echo(b.readByte(),b.readByte(),b.readBlockPos()))
            .consumerMainThread((v,x)->OriginScreen.echo(v)).add();
    }

    private static final int[] LENGTHS={128,62,58,74,13,116,168,144,154,188};
    static void echo(ServerPlayer p,int sound,int page,BlockPos at) {
        var s=Party.session(p);
        if (p.getPersistentData().contains(Recording.ACTIVE) || s.getLong("echo")>now(p)) sound=-1;
        if (sound<0 && page<0) return;
        if (sound>=0) s.putLong("echo",now(p)+LENGTHS[sound]+1);
        TheXerex.CHANNEL.send(PacketDistributor.PLAYER.with(()->p),new Echo(sound,page,at));
    }

    static void open(ServerPlayer p,int mode,int page,BlockPos at) {
        var s=Party.session(p);
        int ticket=p.getRandom().nextInt(Integer.MAX_VALUE)+1;
        s.putInt("ticket",ticket);
        s.putInt("mode",mode);
        s.putInt("option",page);
        s.putLong("station",at.asLong());
        s.putLong("valid",now(p)+2000);
        var data=Progress.data(p);
        var view=new View(ticket,mode,page,Investigation.bits(p),pages(p),choices(p),data.getInt(HISTORY),
                data.getInt(LAST),Math.min(10,Party.day(p)),at);
        TheXerex.CHANNEL.send(PacketDistributor.PLAYER.with(()->p),view);
    }

    static void book(ServerPlayer p,int page) { open(p,0,page,p.blockPosition()); }
    static void message(ServerPlayer p,String key) { p.sendSystemMessage(text(key)); }

    static void goals(ServerPlayer p) {
        var data=Progress.data(p);
        int before=data.getInt("originGoals");
        int achieved=badges(Investigation.bits(p),pages(p));
        if (before==achieved) return;
        for (int i=0;i<GOALS.length;i++) if (has(achieved&~before,i)) {
            var a=p.server.getAdvancements().getAdvancement(TheXerex.id(GOALS[i]));
            if (a!=null) p.getAdvancements().award(a,"found");
        }
        data.putInt("originGoals",achieved);
    }

    static boolean record(ServerPlayer p,int id) {
        if (has(pages(p),id)) return false;
        Progress.data(p).putInt(PAGES,pages(p)|(1<<id));
        for (int i=0;i<RELICS.length;i++) if (id==RELICS[i]) {
            var item=new ItemStack(OBJECTS.get(i).get());
            if (!p.getInventory().contains(item) && !p.addItem(item)) p.drop(item,false,true);
        }
        goals(p);
        echo(p,-1,id,p.blockPosition());
        return true;
    }

    static void revisit(ServerPlayer p,int site) {
        if (Party.day(p)<(site<2?6:site==2?7:8) || site==3 && !has(Investigation.bits(p),8)) return;
        if (record(p,5+site)) {
            echo(p,3,-1,p.blockPosition());
            message(p,"text."+(5+site));
            if (Settings.LATE.get()>0) Visitor.origins(p,site%2==0?Cue.CAT:Cue.CRAUDE,null,0);
        }
    }
    static void enter(ServerPlayer p) {
        if (record(p,10)) echo(p,0,-1,p.blockPosition());
    }

    record Station(int x,int z,Block block,int mode) {}
    static final Station[] STATIONS={
        new Station(0,-5,Blocks.LECTERN,31),new Station(-5,-5,Blocks.LECTERN,32),
        new Station(5,-5,Blocks.LECTERN,33),new Station(-5,5,Blocks.LECTERN,36),
        new Station(5,5,Blocks.SMITHING_TABLE,34),new Station(-5,1,Blocks.REDSTONE_LAMP,SECRET),
        new Station(-5,0,Blocks.CARTOGRAPHY_TABLE,WEST),new Station(5,0,Blocks.CARTOGRAPHY_TABLE,EAST),
        new Station(0,1,Blocks.CARTOGRAPHY_TABLE,DESK),new Station(0,5,Blocks.LODESTONE,CORE),
        new Station(5,-2,Blocks.LODESTONE,10),new Station(-5,-2,Blocks.LODESTONE,11),
        new Station(0,-3,Blocks.AMETHYST_BLOCK,12)
    };

    static int station(Level level,BlockPos at) {
        var o=Ruins.center(at,at.getY()-1);
        int site=Ruins.identify(level,o);
        if (site==3 && at.equals(o.offset(-5,1,-1)) && level.getBlockState(at).getBlock() instanceof AbstractCauldronBlock) return LAB;
        if (site==4) for (var point:STATIONS)
            if (at.equals(o.offset(point.x,1,point.z)) && level.getBlockState(at).is(point.block)) return point.mode;
        return -1;
    }

    @SubscribeEvent
    public void inspect(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand()!=InteractionHand.MAIN_HAND || event.getEntity().isSpectator()) return;
        var at=event.getPos();
        int mode=station(event.getLevel(),at);
        if (mode<0) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));
        if (!(event.getEntity() instanceof ServerPlayer p) || !Party.available(p) || !at.closerToCenterThan(p.position(),6)) return;
        var s=Party.session(p);
        if (s.getLong("touch")>now(p)) return;
        s.putLong("touch",now(p)+5);
        var o=Ruins.center(at,at.getY()-1);
        if (mode!=LAB) enter(p);
        int b=pages(p);
        if (mode==LAB && !has(b,8) || mode!=LAB && mode!=31 && !has(b,9)) { message(p,"locked"); return; }
        if (mode>=30) {
            int id=mode-20;
            if (id==16 && !has(b,15)) { message(p,"locked"); return; }
            if (record(p,id)) {
                echo(p,3,-1,at);
                if (id==12 || id==13) Visitor.origins(p,id==12?Cue.CRAUDE:Cue.CAT,o.offset(0,1,-5),0);
            }
            book(p,id);
            return;
        }
        if (mode>=10) { Trial.contact(p,o,mode-10); return; }
        if (mode==CORE && !Trial.atCore(p,o)) { message(p,"locked"); return; }
        if (mode==DESK && s.contains("trial")) { Trial.decoy(p,o); return; }
        if (mode!=CORE && occupied(p)) { message(p,"busy"); return; }
        if (mode==WEST && !has(b,12) || mode==EAST && !has(b,13) || mode==SECRET && (b&224)!=224
                || mode==DESK && !ready(Party.day(p),b,choices(p))) { message(p,"locked"); return; }
        open(p,mode,-1,at);
    }

    static void reply(ServerPlayer p,Reply answer) {
        if (p==null || !Party.available(p) || answer.ticket<=0 || answer.action>999) return;
        var s=Party.session(p);
        long now=now(p);
        if (s.getInt("ticket")!=answer.ticket || s.getLong("valid")<now || now<s.getLong("reply")) return;
        s.remove("ticket");
        s.putLong("reply",now+2);
        int mode=s.getInt("mode"),action=answer.action,b=pages(p);
        var at=BlockPos.of(s.getLong("station"));
        if (mode==0 && action==1 && has(b,9)) { locate(p,0); return; }
        if (mode==MAP && action==1 && has(b,9)) { locate(p,(s.getInt("sector")+1)%25); return; }
        if (mode==0 || mode==MAP || !at.closerToCenterThan(p.position(),6) || !p.level().hasChunkAt(at)
                || station(p.level(),at)!=(mode==CONFIRM?CORE:mode)) return;
        var o=Ruins.center(at,at.getY()-1);
        if (mode==CORE || mode==CONFIRM) {
            if (!Trial.atCore(p,o)) { message(p,"fail"); return; }
            if (mode==CORE && action==5) { Trial.stop(p); return; }
            int ending=mode==CORE?action-1:s.getInt("option");
            if (!allowed(b,choices(p),ending)) { message(p,"unlock"); return; }
            if (mode==CORE) open(p,CONFIRM,ending,at);
            else if (action==1) Trial.confirm(p,o,ending);
            return;
        }
        if (occupied(p)) return;
        if (mode==LAB && has(b,8) && action==317) {
            record(p,9);
            locate(p,0);
        } else if (mode==SECRET && (b&224)==224 && action==582) {
            record(p,15);
            Investigation.door(p.level(),o.offset(-5,1,3),Blocks.IRON_DOOR);
            book(p,15);
        } else if ((mode==WEST || mode==EAST) && (action==1 || action==2)) {
            Progress.data(p).putInt(CHOICE,choose(choices(p),mode,action));
            message(p,mode==WEST?"warn":"cat");
            Visitor.origins(p,mode==WEST?Cue.CRAUDE:Cue.CAT,o.offset(0,1,0),0);
        } else if (mode==DESK && (action==1 || action==2)) {
            Trial.start(p,o,action==2);
            return;
        } else { message(p,"retry"); return; }
        echo(p,4,-1,at);
    }

    static void locate(ServerPlayer p,int i) {
        var s=Party.session(p);
        if (i==0) s.putLong("anchor",p.blockPosition().asLong());
        s.putInt("sector",i);
        open(p,MAP,-1,sector(BlockPos.of(s.getLong("anchor")),i));
    }

    static boolean manifest(ServerPlayer p) {
        int last=Progress.data(p).getInt(LAST);
        return last==0 || p.getRandom().nextDouble()<Settings.AFTER.get()*weight(last);
    }
    static double weight(int last) { return switch (last) { case 1->.25;case 2->.55;case 3->1.35;case 4->.16;default->1; }; }

    static boolean tick(ServerPlayer p,int day,boolean recording) {
        if (Trial.tick(p)) return true;
        if (day<6 || p.isSleeping()) return false;
        int fresh=chapters(day)&~pages(p);
        if (fresh!=0) {
            int i=Integer.numberOfTrailingZeros(fresh);
            record(p,i);
            echo(p,3,-1,p.blockPosition());
            if (Settings.LATE.get()>0 && !recording && (i==0 || i==1)) Visitor.origins(p,Cue.CRAUDE,null,0);
        }
        if (recording) return false;
        var s=Party.session(p);
        if (s.getLong("originWait")>now(p)) return false;
        s.putLong("originWait",now(p)+600+p.getRandom().nextInt(800));
        if (!manifest(p) || p.getRandom().nextDouble()>=Settings.LATE.get()*Settings.ORIGIN_RATE.get()*.36) return false;
        boolean triad=day>=9 && Settings.enabled(Cue.TRIAD) && p.getRandom().nextDouble()<.048*Settings.RARE.get();
        boolean watcher=day>=8 && (triad || p.getRandom().nextBoolean());
        if (triad || !watcher) Visitor.origins(p,Cue.CRAUDE,null,0);
        if (triad || !watcher && p.getRandom().nextBoolean()) Visitor.origins(p,Cue.CAT,null,0);
        if (watcher) Visitor.origins(p,Cue.WATCHER,null,0);
        echo(p,watcher?2:3,-1,p.blockPosition());
        if (triad) message(p,"glitch");
        return true;
    }

    static final class Relic extends Item {
        final int page;
        Relic(int page) { super(new Properties().stacksTo(1)); this.page=page; }
        @Override public void appendHoverText(ItemStack stack,Level level,List<Component> out,TooltipFlag f) {
            out.add(text("title."+page).copy().withStyle(net.minecraft.ChatFormatting.GOLD));
        }
        @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand) {
            if (player instanceof ServerPlayer p && Party.available(p)) {
                if (!has(pages(p),page)) message(p,"locked");
                else if (page==9) locate(p,0);
                else book(p,page);
                p.getCooldowns().addCooldown(this,15);
            }
            return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand),level.isClientSide);
        }
    }
}
