package fun.mijian.ime;

import java.util.*;

// Letters go straight to the active target. A completion adds only its suffix.
final class EnglishInput {
    private static final List<String> IDLE=Arrays.asList("I","you","the","to","a","is","and","it","hello","thanks","yes","no","we","in","for","of");
    private String word="";
    private boolean chosen, spaced;
    void clear() { word=""; chosen=spaced=false; }
    void letter(char c) {
        if (spaced) clear();
        chosen=false;
        if (word.length()<25) word+=c;
    }
    void space() {
        if (spaced) clear();
        else if (!word.isEmpty()) spaced=true;
    }
    void erase() {
        if (word.length()>=25) clear();
        else if (spaced) spaced=false;
        else if (!word.isEmpty()) word=word.substring(0,word.length()-1);
        chosen=false;
    }
    List<String> choices(EnglishWords dict,boolean predict) {
        if (word.isEmpty()) return IDLE;
        if (chosen || spaced) {
            List<String> next=predict ? dict.next(word) : Collections.emptyList();
            return next.isEmpty() ? IDLE : next;
        }
        return dict.complete(word);
    }
    String display(String candidate,Shift shift) {
        int pos=chosen || spaced ? 0 : word.length();
        if (!shift.active || candidate.length()<=pos) return candidate;
        int end=shift.locked ? candidate.length() : pos+1;
        return candidate.substring(0,pos)+candidate.substring(pos,end).toUpperCase(Locale.ROOT)+candidate.substring(end);
    }
    String select(String candidate) {
        String suffix=spaced ? candidate : chosen ? " "+candidate : candidate.substring(word.length());
        word=candidate;
        chosen=true;
        spaced=false;
        return suffix;
    }
}
