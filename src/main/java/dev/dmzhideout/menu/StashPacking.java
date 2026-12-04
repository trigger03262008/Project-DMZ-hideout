package dev.dmzhideout.menu;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntPredicate;

/** Build an independent compacted plan; locked physical positions are unchanged. */
public final class StashPacking {
    private StashPacking() {}
    public interface Ops<T> {
        boolean empty(T stack);
        int count(T stack);
        int limit(T stack);
        boolean compatible(T a,T b);
        T withCount(T stack,int count);
        T emptyStack();
    }
    public static <T> List<T> compact(List<T> original,IntPredicate locked,Ops<T> ops) {
        List<T> packed=new ArrayList<>();
        List<T> result=new ArrayList<>(original);
        for(int i=0;i<original.size();i++){
            T stack=original.get(i);
            if(locked.test(i)||ops.empty(stack))continue;
            int remaining=ops.count(stack);
            int limit=ops.limit(stack);
            // Retain unusual oversized stacks intact; never normalize away items.
            if(remaining>limit||limit<=1){
                packed.add(ops.withCount(stack,remaining));
                continue;
            }
            for(int j=0;j<packed.size()&&remaining>0;j++){
                T target=packed.get(j);
                if(!ops.compatible(target,stack))continue;
                int room=Math.max(0,Math.min(ops.limit(target),limit)-ops.count(target));
                int moved=Math.min(room,remaining);
                if(moved>0){
                    packed.set(j,ops.withCount(target,ops.count(target)+moved));
                    remaining-=moved;
                }
            }
            if(remaining>0)packed.add(ops.withCount(stack,remaining));
        }
        int next=0;
        for(int i=0;i<result.size();i++)
            if(!locked.test(i))result.set(i,next<packed.size()?packed.get(next++):ops.emptyStack());
        if(next!=packed.size())throw new IllegalStateException("Packing overflow");
        return result;
    }
}
