package fun.mijian.ime;

public class Modes {
    public static void main(String[] args) {
        ModeMemory m=new ModeMemory();
        assert !m.reopen(0);
        m.select(true,100);
        assert m.reopen(300099);
        assert !m.reopen(300100);
        m.select(true,400000);
        m.select(true,550000);
        assert m.reopen(710000);
        m.select(false,710001);
        assert !m.reopen(710002);
        m.select(true,810000);
        assert !m.reopen(10);
        System.out.println("mode defaults, timeout, refresh, ordinary and clock reset OK");
    }
}
