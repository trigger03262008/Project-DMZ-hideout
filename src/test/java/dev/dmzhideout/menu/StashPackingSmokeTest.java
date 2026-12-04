package dev.dmzhideout.menu;

import java.util.List;

public final class StashPackingSmokeTest {
    record Stack(String id,String tag,int count,int limit){}
    static final Stack EMPTY=new Stack("","",0,64);
    static final StashPacking.Ops<Stack> OPS=new StashPacking.Ops<>(){
        public boolean empty(Stack s){return s.count()==0;}
        public int count(Stack s){return s.count();}
        public int limit(Stack s){return s.limit();}
        public boolean compatible(Stack a,Stack b){return a.id().equals(b.id())&&a.tag().equals(b.tag());}
        public Stack withCount(Stack s,int n){return new Stack(s.id(),s.tag(),n,s.limit());}
        public Stack emptyStack(){return EMPTY;}
    };
    public static void main(String[] args){
        var a=new Stack("iron","",40,64);
        var b=new Stack("iron","",30,64);
        var locked=new Stack("iron","",2,64);
        var tagged=new Stack("iron","different",10,64);
        var tool=new Stack("tool","damage=3",1,1);
        var oversized=new Stack("test","",80,64);
        var original=List.of(EMPTY,a,locked,b,EMPTY,tagged,tool,oversized,EMPTY);
        var result=StashPacking.compact(original,i->i==2,OPS);
        assert result.get(0).count()==64;
        assert result.get(1).count()==6;
        assert result.get(2).equals(locked);
        assert result.get(3).equals(tagged);
        assert result.get(4).equals(tool);
        assert result.get(5).equals(oversized);
        assert result.get(6).equals(EMPTY);
        assert result.stream().mapToInt(Stack::count).sum()==original.stream().mapToInt(Stack::count).sum();
        assert StashPacking.compact(result,i->i==2,OPS).equals(result);
        assert StashPacking.compact(original,i->true,OPS).equals(original);
        assert StashPacking.compact(List.of(EMPTY,EMPTY),i->false,OPS).equals(List.of(EMPTY,EMPTY));
        System.out.println("Stash packing: locked positions, tags, limits and conservation OK");
    }
}
