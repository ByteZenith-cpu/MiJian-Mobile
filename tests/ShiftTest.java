package fun.mijian.ime;
public class ShiftTest {
    public static void main(String[] args) {
        Shift s=new Shift();
        s.tap(1,300);
        assert s.active && s.consume() && !s.active;
        s.tap(100,300); s.tap(250,300);
        assert s.locked && !s.consume() && s.active;
        s.tap(300,300);
        assert !s.active && !s.locked;
        s.tap(400,300); s.tap(800,300);
        assert !s.active;
    }
}
