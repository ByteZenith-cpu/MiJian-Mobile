package fun.mijian.ime;
public class Symbols {
    public static void main(String[] args) {
        for (boolean cn:new boolean[]{true,false}) {
            for (char c='a';c<='z';c++) {
                String s=KeySymbols.forKey(""+c,cn);
                assert s.length()==1 && s.equals(KeySymbols.forKey(""+Character.toUpperCase(c),cn));
            }
            assert "1".equals(KeySymbols.forKey("q",cn));
            assert "0".equals(KeySymbols.forKey("p",cn));
            assert KeySymbols.forKey("⌫",cn)==null;
        }
        assert "！".equals(KeySymbols.forKey("z",true));
        assert "!".equals(KeySymbols.forKey("z",false));
    }
}
