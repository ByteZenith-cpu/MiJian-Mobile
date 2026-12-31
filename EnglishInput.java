package fun.mijian.ime;

import java.util.*;

// Letters go straight to the active target. A completion adds only its suffix.
final class EnglishInput {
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
        if (chosen || spaced) return predict ? dict.next(word) : Collections.emptyList();
        return dict.complete(word);
    }
    String select(String candidate) {
        String suffix=spaced ? candidate : chosen ? " "+candidate : candidate.substring(word.length());
        word=candidate;
        chosen=true;
        spaced=false;
        return suffix;
    }
}
