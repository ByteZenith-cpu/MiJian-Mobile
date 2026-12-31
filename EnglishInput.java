package fun.mijian.ime;

import java.util.*;

// Letters go straight to the active target. A completion adds its suffix and one space.
final class EnglishInput {
    private static final List<String> IDLE=Arrays.asList("I","you","the","to","a","is","and","it","hello","thanks","yes","no","we","in","for","of");
    private String word="";
    private boolean autoSpace, spaced;
    void clear() { word=""; autoSpace=spaced=false; }
    void letter(char c) {
        if (spaced) clear();
        autoSpace=false;
        if (word.length()<25) word+=c;
    }
    boolean space() {
        if (autoSpace) { autoSpace=false; return false; }
        if (spaced) clear();
        else if (!word.isEmpty()) spaced=true;
        return true;
    }
    void erase() {
        if (word.length()>=25) clear();
        else if (spaced) spaced=false;
        else if (!word.isEmpty()) word=word.substring(0,word.length()-1);
        autoSpace=false;
    }
    List<String> choices(EnglishWords dict,boolean predict) {
        if (word.isEmpty()) return IDLE;
        if (spaced) {
            List<String> next=predict ? dict.next(word) : Collections.emptyList();
            return next.isEmpty() ? IDLE : next;
        }
        return dict.complete(word);
    }
    String display(String candidate,Shift shift) {
        int pos=spaced ? 0 : word.length();
        if (!shift.active || candidate.length()<=pos) return candidate;
        int end=shift.locked ? candidate.length() : pos+1;
        return candidate.substring(0,pos)+candidate.substring(pos,end).toUpperCase(Locale.ROOT)+candidate.substring(end);
    }
    String select(String candidate) {
        String suffix=spaced ? candidate : candidate.substring(word.length());
        word=candidate;
        autoSpace=spaced=true;
        return suffix+" ";
    }
}
