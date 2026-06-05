package ir;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class IRBlock {
    
    public int id;
    
    public IRInstruction start, end;

    public List<IRInstruction> instructions;
    public Set<IRInstruction> gen, kill, in, out;

    public List<IRBlock> parents, children;



    public IRBlock(int id, IRInstruction start) {
        this.instructions = new ArrayList<IRInstruction>();
        this.start = start;
        this.end = null;
        this.id = id;
        this.kill = new HashSet<IRInstruction>();
        this.gen = new HashSet<IRInstruction>();
        this.in = new HashSet<IRInstruction>();
        this.out = new HashSet<IRInstruction>();
        this.parents = new ArrayList<IRBlock>();
        this.children = new ArrayList<IRBlock>();
    }
}
