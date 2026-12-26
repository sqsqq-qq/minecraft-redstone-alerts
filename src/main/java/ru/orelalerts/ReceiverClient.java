package ru.orelalerts;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.network.PacketDistributor;

@Mod(value="orelalerts",dist=Dist.CLIENT)
public class ReceiverClient {
    public ReceiverClient() {
        Siren.play = SirenLoop::start;
        Siren.open = (pos,state) -> Minecraft.getInstance().setScreen(new SirenPanel(pos,state));
        Receiver.open = (pos,state) -> Minecraft.getInstance().setScreen(new Panel(pos,state));
    }
    private static final class SirenPanel extends Screen {
        final BlockPos pos;
        int step,gain;
        SirenPanel(BlockPos pos,BlockState s) {
            super(Component.literal("Настройка сирены"));
            this.pos=pos;
            step=s.getValue(Siren.RANGE_STEP);
            gain=s.getValue(Siren.GAIN);
        }
        private Component label(boolean radius) {
            return Component.literal(radius ? "Радиус: "+step*8+" блоков" : "Громкость: "+gain*5+"%");
        }
        private void slider(int y,boolean radius) {
            addRenderableWidget(new net.minecraft.client.gui.components.AbstractSliderButton(
                    width/2-110,y,220,20,label(radius),radius?(step-8)/56.0:gain/20.0) {
                @Override protected void updateMessage() { setMessage(label(radius)); }
                @Override protected void applyValue() {
                    if(radius) step=8+(int)Math.round(value*56);
                    else gain=(int)Math.round(value*20);
                }
            });
        }
        @Override protected void init() {
            int x=width/2-110,y=height/2-30;
            slider(y,true);
            slider(y+26,false);
            addRenderableWidget(Button.builder(Component.literal("Сохранить"),b->{
                PacketDistributor.sendToServer(new Siren.Pulse(pos,step,gain));
                onClose();
            }).bounds(x,y+60,108,20).build());
            addRenderableWidget(Button.builder(Component.literal("Отмена"),b->onClose()).bounds(x+112,y+60,108,20).build());
        }
        @Override public boolean isPauseScreen() { return false; }
        @Override public void render(GuiGraphics g,int mx,int my,float dt) {
            super.render(g,mx,my,dt);
            g.drawCenteredString(font,title,width/2,height/2-52,0xffffff);
        }
    }
    private static final class Panel extends Screen {
        final BlockPos pos;
        int mode;
        boolean invert;
        Panel(BlockPos pos,BlockState s) {
            super(Component.literal("Приёмник оповещений"));
            this.pos=pos;
            mode=s.getValue(Receiver.MODE);
            invert=s.getValue(Receiver.INVERT);
        }
        Component modeLabel() {
            return Component.literal("Режим: "+switch(mode) {
                case 1 -> "БПЛА";
                case 2 -> "Ракетная опасность";
                default -> "Любая опасность";
            });
        }
        Component invertLabel() { return Component.literal("Инверсия: "+(invert?"вкл.":"выкл.")); }
        @Override protected void init() {
            int x=width/2-106, y=height/2-34;
            addRenderableWidget(Button.builder(modeLabel(),b -> {
                mode=(mode+1)%3; b.setMessage(modeLabel());
            }).bounds(x,y,212,20).build());
            addRenderableWidget(Button.builder(invertLabel(),b -> {
                invert=!invert; b.setMessage(invertLabel());
            }).bounds(x,y+24,212,20).build());
            addRenderableWidget(Button.builder(Component.literal("Сохранить и дать 15 на 5 сек."),b -> save(true))
                .bounds(x,y+48,212,20).build());
            addRenderableWidget(Button.builder(Component.literal("Сохранить"),b -> save(false)).bounds(x,y+76,104,20).build());
            addRenderableWidget(Button.builder(Component.literal("Отмена"),b -> onClose()).bounds(x+108,y+76,104,20).build());
        }
        void save(boolean test) {
            PacketDistributor.sendToServer(new OrelAlerts.Change(pos,mode,invert,test));
            onClose();
        }
        @Override public boolean isPauseScreen() { return false; }
        @Override public void render(GuiGraphics g,int mx,int my,float dt) {
            super.render(g,mx,my,dt);
            int x=width/2,y=height/2;
            g.drawCenteredString(font,title,x,y-74,0xffffff);
            var s=minecraft.level.getBlockState(pos);
            if(!(s.getBlock() instanceof Receiver)) { onClose(); return; }
            boolean ok=s.getValue(Receiver.ONLINE);
            g.drawCenteredString(font,(ok?"Связь есть":"Нет свежих данных")+"  •  Сигнал "+(Receiver.active(s)?15:0),
                x,y-55,ok?0x79efc6:0xffbb60);
        }
    }
}
