package ru.orelalerts;

import java.nio.file.*;

public class SignalCheck {
    private static String article(String name) {
        return "<article data-title=\"" + name + "\"></article>";
    }
    public static void main(String[] args) throws Exception {
        String d=article("Опасность по БПЛА в Орловской области");
        String m=article("Ракетная опасность в Орловской области");
        String dc=article("Отбой опасности по БПЛА в Орловской области");
        String mc=article("Орловская область: отбой ракетной опасности");
        assert Signals.parse(d+m+dc+mc).equals(new Signals(1,1));
        assert Signals.parse(dc+d+m+mc).equals(new Signals(0,1));
        assert Signals.parse(mc+d+m+dc).equals(new Signals(1,0));
        assert Signals.parse(mc+dc+m+d).equals(new Signals(0,0));
        assert Signals.parse(article("Фиксация БПЛА в Ливенском районе")).equals(Signals.UNKNOWN);
        assert Signals.parse(dc).fill(new Signals(1,1)).equals(new Signals(0,1));
        assert Signals.UNKNOWN.output(1,false,true);
        assert !Signals.UNKNOWN.output(0,true,false);
        for(int i=0;i<4;i++) {
            var s=new Signals(i&1,i>>1);
            for(int mode=0;mode<3;mode++) {
                boolean expected=mode==0 ? i!=0 : (i&mode)!=0;
                assert s.output(mode,false,false)==expected;
                assert s.output(mode,true,true)!=expected;
            }
        }
        try {Signals.parse("<html>Error</html>"); throw new AssertionError();}
        catch(IllegalArgumentException expected) {}
        if(args.length>0 && args[0].equals("--live")) {
            try(var client=java.net.http.HttpClient.newHttpClient()) {
                var snapshot=Monitor.read(client,"https://bplarussia.ru/region/orlovskaya-oblast/");
                assert !snapshot.incomplete();
                System.out.println("Both categories recognized on live page");
            }
        } else if(args.length>0) {
            var snapshot=Signals.parse(Files.readString(Path.of(args[0])));
            assert !snapshot.incomplete();
        }
        for(int radius=64;radius<=512;radius+=8) {
            for(int gain=0;gain<=20;gain++) {
                assert SirenSettings.volume(radius,gain,0)==gain/20f;
                assert SirenSettings.volume(radius,gain,radius/2.0)==gain/40f;
                assert SirenSettings.volume(radius,gain,radius)==0;
                assert SirenSettings.volume(radius,gain,radius+1)==0;
            }
        }
        for(int distance:new int[]{208,209,255,256,320,480,511,512,513}) {
            assert SirenSettings.needsSimulation(512,distance*distance)==(distance<512);
            assert (SirenSettings.volume(512,11,distance)>0)==(distance<512);
            assert SirenSettings.needsSimulation(256,distance*distance)==(distance<256);
        }
        System.out.println("Signal and siren checks passed");
    }
}

