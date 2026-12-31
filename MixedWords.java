package fun.mijian.ime;

import java.io.*;
import java.util.*;

final class MixedWords {
    private final Map<Character,Map<Integer,List<String>>> buckets = new HashMap<>();

    void load(InputStream input) throws IOException {
        buckets.clear();
        try (BufferedReader reader=new BufferedReader(new InputStreamReader(input,"UTF-8"))) {
            String line;
            while ((line=reader.readLine())!=null) {
                int pos=line.indexOf('\t')+1;
                if (pos<=1 || line.length()<=pos) continue;
                Map<Integer,List<String>> sizes=buckets.computeIfAbsent(line.charAt(pos),key->new HashMap<>());
                int maxLength=line.length()-2*(pos-1);
                for (int band=(pos-1)/4;band<=Math.min(12,maxLength/4);band++)
                    sizes.computeIfAbsent(band,key->new ArrayList<>()).add(line);
            }
        }
    }

    private static char alternate(char c) {
        switch(c) {
            case 'n': return 'l';
            case 'l': return 'n';
            case 'h': return 'f';
            case 'f': return 'h';
            default: return 0;
        }
    }

    // Consume a syllable as its initial or its full spelling. At a boundary
    // one repeated letter may serve as both the final and next initial.
    private static boolean match(String row,int pos,String input,int at,boolean fuzzy,boolean smart) {
        if (pos>=row.length()) return at==input.length();
        if (at>=input.length()) return false;
        char first=row.charAt(pos);
        if (first!=input.charAt(at) && (!fuzzy || alternate(first)!=input.charAt(at))) return false;
        int end=row.indexOf(' ',pos);
        if (end<0) end=row.length();
        if (smart && match(row,end+1,input,at+1,fuzzy,true)) return true;
        int i=pos+1, j=at+1;
        if (fuzzy && (first=='z'||first=='s'||first=='c')) {
            if (i<end && row.charAt(i)=='h') i++;
            if (j<input.length() && input.charAt(j)=='h') j++;
        }
        while (i<end && j<input.length() && row.charAt(i)==input.charAt(j)) { i++; j++; }
        if (fuzzy && i>pos && row.charAt(i-1)=='n') {
            if (i==end-1 && row.charAt(i)=='g' && match(row,end+1,input,j,true,smart)) return true;
            if (i==end && j<input.length() && input.charAt(j)=='g' && match(row,end+1,input,j+1,true,smart)) return true;
        }
        if (i!=end) return false;
        if (match(row,end+1,input,j,fuzzy,smart)) return true;
        return smart && j>at+1 && end+1<row.length() && row.charAt(end-1)==row.charAt(end+1)
            && match(row,end+1,input,j-1,fuzzy,true);
    }

    List<String> find(String input,boolean fuzzy,boolean smart) {
        List<String> result=new ArrayList<>(4);
        if (input==null || input.length()<2 || input.length()>48 || (!fuzzy && !smart)) return result;
        char first=input.charAt(0);
        collect(result,first,input,false,smart,3);
        if (fuzzy) {
            collect(result,first,input,true,smart,5);
            char other=alternate(first);
            if (other!=0) collect(result,other,input,true,smart,6);
        }
        return result;
    }

    private void collect(List<String> result,char initial,String input,boolean fuzzy,boolean smart,int limit) {
        Map<Integer,List<String>> sizes=buckets.get(initial);
        if (sizes==null) return;
        for (String row:sizes.getOrDefault(input.length()/4,Collections.emptyList())) {
            int split=row.indexOf('\t');
            if (split>input.length() || row.length()-2*split<input.length()) continue;
            if (match(row,split+1,input,0,fuzzy,smart)) {
                String word=row.substring(0,split);
                if (!result.contains(word)) result.add(word);
                if (result.size()>=limit) return;
            }
        }
    }
}
