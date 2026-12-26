package ru.orelalerts;

final class SirenSettings {
    static boolean needsSimulation(int radius,double distanceSquared) {
        return radius>0 && distanceSquared < (double)radius*radius;
    }
    static float volume(int radius,int gain,double distance) {
        return (float)(gain/20.0 * Math.max(0,1-distance/radius));
    }
}
