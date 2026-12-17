package br.thexerex;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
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
import net.minecraftforge.registries.*;

final class Investigation {
    static final DeferredRegister<Item> ITEMS=DeferredRegister.create(ForgeRegistries.ITEMS,TheXerex.ID);
    static final List<RegistryObject<Item>> OBJECTS=java.util.stream.IntStream.range(0,5)
            .mapToObj(i -> ITEMS.<Item>register(List.of("fragment","detector","diary","lab_key","record_028").get(i),
                    () -> new Evidence(i+9))).toList();
    static final int ENTRIES=21, ARCHIVE=-1, SCAN=-2, NO_SCREEN=-3, OFFER=-4, LISTEN=-5, ORIGINS=-6;
    private static final String[] BADGES={"contact","someone","file","who","secret","close"};
    private static final int[] PAGES={4,5,7,20};
    private static final String LAST="thexerex:request";
    record Update(int bits,int shared,boolean sharing,int page,int news,int sound,BlockPos at) {}
    record Request(int action,BlockPos at,String digits) {
        void encode(net.minecraft.network.FriendlyByteBuf b) {
            b.writeByte(action);
            b.writeBlockPos(at).writeUtf(digits,3);
        }
        static Request decode(net.minecraft.network.FriendlyByteBuf b) {
            Request invalid=new Request(0,BlockPos.ZERO,"");
            if (b.readableBytes()<10 || b.readableBytes()>13) return invalid;
            int action=b.readByte();
            BlockPos pos=b.readBlockPos();
            int count=b.readUnsignedByte(); // Canonical one-byte length for 0–3 ASCII digits.
            if (count!=b.readableBytes() || count>3) return invalid;
            String digits=b.readCharSequence(count,java.nio.charset.StandardCharsets.US_ASCII).toString();
            if (digits.chars().anyMatch(c->c<'0' || c>'9')) return invalid;
            boolean ok=switch (action) {
                case ORIGINS,LISTEN,SCAN,ARCHIVE -> count==0 && pos.equals(BlockPos.ZERO);
                case OFFER -> count>=1 && count<=2 && pos.equals(BlockPos.ZERO);
                case 2,3 -> count==3;
                default -> false;
            };
            return ok ? new Request(action,pos,digits) : invalid;
        }
    }
    static Component text(String key) { return Component.translatable("thexerex.case."+key); }

    static void network() {
        TheXerex.CHANNEL.messageBuilder(Update.class,3,NetworkDirection.PLAY_TO_CLIENT)
                .encoder((s,b)->{ b.writeInt(s.bits).writeInt(s.shared).writeBoolean(s.sharing).writeByte(s.page).writeByte(s.news).writeByte(s.sound); b.writeBlockPos(s.at); })
                .decoder(b->new Update(b.readInt(),b.readInt(),b.readBoolean(),b.readByte(),b.readByte(),b.readByte(),b.readBlockPos()))
                .consumerMainThread((s,c)->CaseScreen.receive(s)).add();
        TheXerex.CHANNEL.messageBuilder(Request.class,4,NetworkDirection.PLAY_TO_SERVER)
                .encoder(Request::encode)
                .decoder(Request::decode)
                .consumerMainThread((s,c)->request(c.get().getSender(),s)).add();
    }

    // A borrowed object also works. Its imprint is retained without minting another copy.
    private static void examine(ServerPlayer p,int id) {
        int more=1<<id;
        if (id==11 || id==13) more |= 1<<(id==11?6:8);
        if (id==9 || id==10 || id==12) discover(Progress.data(p),more);
        else {
            discover(Progress.data(p),1<<id);
            award(p,more,NO_SCREEN,-1,p.blockPosition());
        }
    }

    static int bits(Player p) { return Progress.data(p).getInt("case028"); }
    static boolean has(int bits,int i) { return (bits & (1<<i))!=0; }
    static int badges(int b) {
        return ((b&15)!=0?1:0) | (has(b,5)?2:0) | (has(b,8)?4:0) | (has(b,7)?8:0) |
                (has(b,6)?16:0) | ((b&496)==496?32:0);
    }

    // Returns only the new bits. No duplicated grants after re-reading, death or relogging.
    static int discover(CompoundTag tag,int more) {
        int before=tag.getInt("case028");
        tag.putInt("case028",before|more);
        return more & ~before;
    }

    private static void send(ServerPlayer p,int page,int news,int sound,BlockPos at) {
        if (page==ENTRIES+2 || page==ENTRIES+3) {
            var pending=Party.session(p);
            pending.putLong("panel",at.asLong());
            pending.putLong("expires",p.level().getGameTime()+2400);
        }
        if (p.getPersistentData().contains(Recording.ACTIVE)) sound=-1;
        TheXerex.CHANNEL.send(PacketDistributor.PLAYER.with(()->p),new Update(bits(p),Relay.notes(p),Settings.SHARE.get(),page,news,sound,at));
    }

    static void award(ServerPlayer p,int more,int page,int sound,BlockPos at) {
        int fresh=discover(Progress.data(p),more);
        if (fresh!=0 && Origins.pages(p)!=0) Origins.goals(p);
        if (fresh==0 && page==NO_SCREEN && sound<0) return;
        for (int i=9;i<=13;i++) if (has(fresh,i)) {
            var item=new ItemStack(OBJECTS.get(i-9).get());
            if (!p.getInventory().contains(item) && !p.addItem(item)) p.drop(item,false,true);
        }
        int unlocked=badges(bits(p)) & ~badges(bits(p)^fresh);
        for (int i=0;i<BADGES.length;i++) if (has(unlocked,i)) {
            var a=p.server.getAdvancements().getAdvancement(TheXerex.id(BADGES[i]));
            if (a!=null) p.getAdvancements().award(a,"found");
        }
        int notice=unlocked!=0 ? ENTRIES+31-Integer.numberOfLeadingZeros(unlocked) :
                fresh==0 ? -1 : Integer.numberOfTrailingZeros(fresh);
        send(p,page,notice,sound,at);
    }

    static boolean ready(int b,int site) {
        return switch (site) {
            case 1 -> has(b,9);
            case 2 -> has(b,4) && has(b,5) && has(b,7);
            case 3 -> has(b,6) && has(b,12) && has(b,20);
            default -> false;
        };
    }
    static boolean solves(int b,int site,String code) {
        return ready(b,site) && (site==2 && "639".equals(code) || site==3 && "741".equals(code));
    }

    static void request(ServerPlayer p, Request req) {
        if (req.action==0 || p==null || !Party.available(p)) return;
        long now=p.serverLevel().getGameTime();
        var data=Party.session(p);
        if (data.contains(LAST) && now>=data.getLong(LAST) && now-data.getLong(LAST)<5) return;
        data.putLong(LAST,now);
        if (req.action<0 && !req.at.equals(BlockPos.ZERO)) return;
        if (req.action==OFFER && req.digits.matches("[0-9]{1,2}")) {
            Relay.share(p,Integer.parseInt(req.digits),now);
            return;
        }
        if (req.action<0 && !req.digits.isEmpty()) return;
        if (req.action==ORIGINS) { Origins.book(p,-1); return; }
        if (req.action==LISTEN && Settings.SHARE.get()) {
            Party.session(p).putLong("listen",now+1200);
            p.displayClientMessage(text("listening"),true);
        } else if (req.action==ARCHIVE) send(p,ARCHIVE,-1,-1,p.blockPosition());
        else if (req.action==SCAN && has(bits(p),10)) scan(p);
        else if ((req.action==2 || req.action==3) && req.at.closerToCenterThan(p.position(),5.5)
                && p.level().hasChunkAt(req.at) && p.level().getBlockState(req.at).is(Blocks.CARTOGRAPHY_TABLE)) {
            if (!data.contains("panel") || data.getLong("panel")!=req.at.asLong() || data.getLong("expires")<now) return;
            data.remove("panel");
            BlockPos o=Ruins.center(req.at,req.at.getY()-1);
            if (!req.at.equals(o.offset(2,1,0)) || Ruins.identify(p.level(),o)!=req.action) return;
            if (req.action==3 && "174".equals(req.digits) && Relay.open(p,o)) return;
            if (!solves(Relay.evidence(p),req.action,req.digits)) { p.displayClientMessage(text("retry"),true); return; }
            unlock(p,o,req.action);
        }
    }

    private static void scan(ServerPlayer p) {
        var tag=Progress.data(p);
        long now=p.level().getGameTime(), previous=tag.getLong("lastScan");
        if (tag.contains("lastScan") && now>=previous && now-previous<40) return;
        tag.putLong("lastScan",now);
        BlockPos best=null;
        int match=-1;
        for (int site=3;site>=2 && best==null;site--) {
            var base=Ruins.center(p.blockPosition(),Ruins.DEPTH[site]);
            for (int x=-4;x<=4;x++) for (int z=-4;z<=4;z++) {
                var pos=base.offset(x*16,0,z*16);
                if ((best==null || p.distanceToSqr(pos.getCenter())<p.distanceToSqr(best.getCenter()))
                        && Ruins.identify(p.level(),pos)==site) { best=pos; match=site; }
            }
        }
        p.displayClientMessage(best==null?text("none"):text("title."+match).copy().append("   "+best.toShortString()),true);
    }

    static void door(Level level,BlockPos at,Block type) {
        var state=level.getBlockState(at);
        if (state.is(type) && type instanceof DoorBlock door && !door.isOpen(state))
            door.setOpen(null,level,state,at,true);
    }

    private static void unlock(ServerPlayer p,BlockPos o,int site) {
        if (site!=2) door(p.level(),o.offset(0,1,3),Blocks.IRON_DOOR);
        int page=13+site;
        boolean fresh=!has(bits(p),page);
        award(p,(1<<page) | (site==2?1<<12:0),page,fresh?5:-1,o);
        if (fresh) reaction(p,o,site,true);
    }

    @SubscribeEvent
    public void inspect(PlayerInteractEvent.RightClickBlock e) {
        if (e.getHand()!=InteractionHand.MAIN_HAND || e.getEntity().isSpectator()) return;
        var pos=e.getPos();
        var level=e.getLevel();
        var o=Ruins.center(pos,pos.getY()-1);
        int site=Ruins.identify(level,o);
        if (site<0 || site==4) return;
        var state=level.getBlockState(pos);
        boolean book=state.is(Blocks.LECTERN) && pos.equals(o.offset(-2,1,0));
        boolean vault=(site==1 || site==3) && state.is(Blocks.LECTERN) && pos.equals(o.offset(0,1,5));
        boolean shelf=site==1 && state.is(Blocks.BOOKSHELF) && pos.equals(o.offset(-2,1,2));
        boolean panel=site>=2 && state.is(Blocks.CARTOGRAPHY_TABLE) && pos.equals(o.offset(2,1,0));
        boolean lamp=site==3 && state.is(Blocks.REDSTONE_LAMP) && (pos.equals(o.offset(5,1,0)) || pos.equals(o.offset(-5,1,0)));
        if (!book && !vault && !shelf && !panel && !lamp) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide));
        if (!(e.getEntity() instanceof ServerPlayer p) || !pos.closerToCenterThan(p.position(),6)) return;
        if (p.getMainHandItem().getItem() instanceof Evidence held) examine(p,held.entry);
        int b=bits(p);
        if (lamp) { Relay.arm(p,o,Integer.signum(pos.getX()-o.getX())); return; }
        if (shelf || panel) {
            if (site==3 && !Relay.team(p,o).isEmpty()) send(p,ENTRIES+site,-1,-1,pos);
            else if (has(b,13+site)) unlock(p,o,site);
            else if (!ready(Relay.evidence(p),site)) p.displayClientMessage(text("lock"+site),true);
            else if (shelf) unlock(p,o,site);
            else send(p,ENTRIES+site,-1,-1,pos);
            return;
        }
        if (vault && !has(b,13+site)) { p.displayClientMessage(text("closed"),true); return; }
        int page=vault ? (site==1?6:8) : PAGES[site];
        int items=switch (page) { case 4 -> 1<<9; case 5 -> 1<<10; case 6 -> 1<<11; case 8 -> 1<<13; default -> 0; };
        boolean fresh=!has(b,page);
        award(p,(1<<site)|(1<<page)|items,page,fresh?4:-1,pos);
        if (book) Origins.revisit(p,site);
        if (page==20 && Settings.RELAY.get()) p.sendSystemMessage(text("relayHint"));
        if (fresh) reaction(p,o,site,page==8);
    }

    static boolean testimony(ServerPlayer p,boolean friend) {
        int page=friend?18:17;
        if ((bits(p)&496)==0 || has(bits(p),page)) return false;
        award(p,1<<page,NO_SCREEN,-1,p.blockPosition());
        p.sendSystemMessage(text("text."+page));
        return true;
    }

    static void tick(ServerPlayer p,CompoundTag data) {
        BlockPos pos=p.blockPosition();
        var o=Ruins.center(pos,pos.getY()-1);
        int site=Ruins.identify(p.level(),o);
        if (site<0 || Math.max(Math.abs(pos.getX()-o.getX()),Math.abs(pos.getZ()-o.getZ()))>=Ruins.RADII[site]) return;
        if (site==4) { Origins.enter(p); return; }
        if (!has(bits(p),site)) {
            award(p,1<<site,NO_SCREEN,site,o);
            data.putLong("caseWait",p.level().getGameTime()+180);
            return;
        }
        long now=p.level().getGameTime();
        if (Settings.STORY_FEAR.get()==0 || now<data.getLong("caseWait") ||
                p.getRandom().nextDouble()>=Settings.STORY_RATE.get()*Settings.STORY_FEAR.get()*.065) return;
        data.putLong("caseWait",now+600+p.getRandom().nextInt(700));
        boolean steps=Settings.enabled(Cue.STEPS) && p.getRandom().nextBoolean();
        if (steps) {
            Cue.STEPS.send(p,o.north(2),1);
            award(p,1<<19,NO_SCREEN,-1,o);
        } else door(p.level(),o.offset(0,1,-Ruins.RADII[site]),Blocks.SPRUCE_DOOR);
        if (site==3 || site==1 && p.level().isNight()) p.displayClientMessage(text(site==3?"hum":"late"),true);
        send(p,NO_SCREEN,-1,site+6,o);
        reaction(p,o,site,false);
        data.putInt("wait",Math.max(12,data.getInt("wait")));
    }

    private static void reaction(ServerPlayer p,BlockPos o,int site,boolean important) {
        if (p.getPersistentData().contains(Recording.ACTIVE) || Settings.STORY_FEAR.get()==0 ||
                p.getRandom().nextDouble()>=Settings.STORY_RATE.get()*Settings.STORY_FEAR.get()*(important ? .91 : .55)) return;
        int day=1+(int)(Progress.data(p).getDouble("lived")/24000);
        Cue cue=site>=2 && day>=3 ? (site==3 && day>=5 && Settings.PURSUIT.get()>0 ? Cue.HUNT : Cue.WATCHER)
                : site==1 || p.getRandom().nextInt(4)==0 ? Cue.CAT : Cue.HOME;
        if (!Settings.enabled(cue) || cue==Cue.HOME && !Settings.COMPANION.get()) return;
        var spot=o.offset(0,1,site>=2?-5:-2);
        if (spot.closerToCenterThan(p.position(),2.5)) spot=o.offset(0,1,2);
        Visitor.story(p,day,cue,spot);
    }

    private static class Evidence extends Item {
        final int entry;
        Evidence(int entry) { super(new Properties().stacksTo(1)); this.entry=entry; }
        @Override public void appendHoverText(ItemStack stack,Level level,List<Component> lines,TooltipFlag flag) {
            lines.add(text("text."+entry).copy().withStyle(net.minecraft.ChatFormatting.GRAY));
        }
        @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand) {
            var stack=player.getItemInHand(hand);
            if (player instanceof ServerPlayer p) {
                examine(p,entry);
                if (entry==10) scan(p);
                else send(p,entry==11?6:entry==13?8:entry,-1,-1,p.blockPosition());
            }
            return InteractionResultHolder.sidedSuccess(stack,level.isClientSide);
        }
    }
}
