package fun.mijian.ime;

import java.io.*;
import java.util.*;

final class EnglishWords {
    private final Map<Character,List<String>> buckets=new HashMap<>();
    private final Map<String,String> pairs=new HashMap<>();

    void load(InputStream input) throws IOException {
        buckets.clear();
        try (BufferedReader in=new BufferedReader(new InputStreamReader(input,"UTF-8"))) {
            String line;
            while ((line=in.readLine())!=null) {
                if (!line.isEmpty()) buckets.computeIfAbsent(line.charAt(0),k->new ArrayList<>()).add(line);
            }
        }
        // Short conversational continuations, independent of user history.
        for (String row: new String[]{"hello world there everyone how","hi there everyone how","how are do is much many",
                "are you we they going","you are can have want know","thank you everyone","thanks for again so",
                "good morning night evening luck afternoon","i am have will can think love","am happy going sorry",
                "love you it this","see you the","to the be get do","we are can have will","have a to been you",
                "can you we I do","what is are do about","is a the it this","the best first next same",
                "a good lot few little","in the a my","for the your a me","on the my a","my name friend family",
                "nice to work day","please let send help","let me us","do you not it","want to a you",
                "will be have do","happy birthday new to","new year day one","it is was will","this is time week",
                "and the I you","of the course my","would like you be","like to a this","be there a able"}) {
            int split=row.indexOf(' ');
            pairs.put(row.substring(0,split),row.substring(split+1));
        }
    }

    List<String> complete(String typed) {
        if (typed.isEmpty()) return Collections.emptyList();
        String key=typed.toLowerCase(Locale.ROOT);
        LinkedHashSet<String> hits=new LinkedHashSet<>();
        if ("hello".startsWith(key)) hits.add("hello");
        if (key.equals("t") || key.equals("th")) hits.add("the");
        if ("thank".startsWith(key)) hits.add("thank");
        if ("world".startsWith(key) && key.length()>=2) hits.add("world");
        for (String word:buckets.getOrDefault(key.charAt(0),Collections.emptyList())) {
            if (word.startsWith(key)) hits.add(word);
            if (hits.size()>=10) break;
        }
        List<String> result=new ArrayList<>();
        boolean caps=typed.length()>1 && typed.equals(typed.toUpperCase(Locale.ROOT));
        for (String hit:hits) {
            String tail=hit.substring(typed.length());
            result.add(typed+(caps ? tail.toUpperCase(Locale.ROOT) : tail));
        }
        return result;
    }

    List<String> next(String word) {
        String phrase=pairs.get(word.toLowerCase(Locale.ROOT));
        return phrase==null ? Collections.emptyList() : Arrays.asList(phrase.split(" "));
    }
}
