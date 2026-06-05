import ir.*;
import ir.IRInstruction.OpCode;
import ir.datatype.IRArrayType;
import ir.datatype.IRIntType;
import ir.datatype.IRType;
import ir.operand.IRConstantOperand;
import ir.operand.IRLabelOperand;
import ir.operand.IROperand;
import ir.operand.IRVariableOperand;

import java.io.PrintStream;
import java.util.*;

public class Optimizer {
    
    static List<OpCode> critOpCodes = Arrays.asList(OpCode.GOTO, OpCode.BREQ, OpCode.BRNEQ, OpCode.BRLT, OpCode.BRGT, OpCode.BRLEQ, OpCode.BRGEQ,
        OpCode.RETURN, OpCode.CALL, OpCode.CALLR, OpCode.ARRAY_STORE, OpCode.LABEL);
    //Make sure to check ASSIGN if it assigns to an array

    public static void main(String[] args) throws Exception {
        // Parse the IR file
        IRReader irReader = new IRReader();
        IRProgram program = irReader.parseIRFile(args[0]);

        // Print the IR to another file
        IRPrinter filePrinter = new IRPrinter(new PrintStream(args[1]));

        // Create an IR printer that prints to stdout
        IRPrinter irPrinter = new IRPrinter(new PrintStream(System.out));

        // Print all instructions that stores a constant to an array
        System.out.println("Instructions that stores a constant to an array:");
        for (IRFunction function : program.functions) {
            for (IRInstruction instruction : function.instructions) {
                if (instruction.opCode == IRInstruction.OpCode.ARRAY_STORE) {
                    if (instruction.operands[0] instanceof IRConstantOperand) {
                        System.out.print(String.format("Line %d:", instruction.irLineNumber));
                        irPrinter.printInstruction(instruction);
                    }
                }
            }
        }
        System.out.println();

        // Print the name of all int scalars and int arrays with a size of 1
        System.out.println("Int scalars and 1-sized arrays:");
        for (IRFunction function : program.functions) {
            List<String> vars = new ArrayList<>();
            for (IRVariableOperand v : function.variables) {
                IRType type = v.type;
                // For each unique data type, only one IRType object will be created
                // so that IRType objects can be compared using '=='
                if (type == IRIntType.get() || type == IRArrayType.get(IRIntType.get(), 1))
                    vars.add(v.getName());
            }
            if (!vars.isEmpty())
                System.out.println(function.name + ": " + String.join(", ", vars));
        }
        System.out.println();

        // Print all variables that are declared but not used (including unused parameters)
        System.out.println("Unused variables/parameters:");
        for (IRFunction function : program.functions) {
            // IROperand objects are not shared between instructions/parameter list/variable list
            // They should be compared using their names
            Set<String> vars = new HashSet<>();
            // Parameters are not included in the variable list
            for (IRVariableOperand v : function.parameters)
                vars.add(v.getName());
            for (IRVariableOperand v : function.variables)
                vars.add(v.getName());
            for (IRInstruction instruction : function.instructions)
                for (IROperand operand : instruction.operands)
                    if (operand instanceof IRVariableOperand) {
                        IRVariableOperand variableOperand = (IRVariableOperand) operand;
                        vars.remove(variableOperand.getName());
                    }
            if (!vars.isEmpty())
                System.out.println(function.name + ": " + String.join(", ", vars));
        }
        System.out.println();

        List<IRInstruction> worklist = new ArrayList<>();
        IRInstruction curr;

        List<IRBlock> blocks;


        for (IRFunction function: program.functions) {
            System.out.println("Function Start " + function.instructions.size());
            for (int i = 0; i < function.instructions.size(); i++) {
                IRInstruction inst = function.instructions.get(i);
                System.out.print(inst.irLineNumber + " (" + i + ") " + inst.opCode + " [");
                for (IROperand op : inst.operands) {
                    System.out.print(" " + op.toString());
                }
                System.out.print("]");
                System.out.println();
            }

            //START MOD
            for (IRInstruction inst : function.instructions) {
                inst.populateInOut();
            }

            blocks = new ArrayList<IRBlock>();
            int n = function.instructions.size();
            for (int i  = 0; i < n; i++) {
                if (isLeader(function, i)) {
                    blocks.add(new IRBlock(blocks.size(), function.instructions.get(i)));
                }
            }
            for (int i = 0; i < blocks.size(); i++) {
                int j = blocks.get(i).start.irLineNumber - function.instructions.get(0).irLineNumber + 1;
                while (j < n && !isLeader(function, j)) {
                    j++;
                }
                j--;
                blocks.get(i).end = function.instructions.get(j);
                OpCode jOp = function.instructions.get(j).opCode;
                if (Arrays.asList(OpCode.BREQ, OpCode.BRNEQ, OpCode.BRLT, OpCode.BRGT, OpCode.BRLEQ, OpCode.BRGEQ).contains(jOp)) {
                    System.out.println(i + " ends in a Branch");
                    for (int k = 0; k < blocks.size(); k++) {
                        if (blocks.get(k).start.opCode == OpCode.LABEL &&
                                ((IRLabelOperand) blocks.get(k).start.operands[0]).getName().equals(((IRLabelOperand) function.instructions.get(j).operands[0]).getName())) {
                            blocks.get(i).children.add(blocks.get(k));
                            blocks.get(k).parents.add(blocks.get(i));
                        }
                    }
                    if (i + 1 < blocks.size()) {
                        blocks.get(i).children.add(blocks.get(i + 1));
                        blocks.get(i + 1).parents.add(blocks.get(i));
                    }
                } else if (jOp == OpCode.GOTO) {
                    System.out.println(i + " ends in a GOTO");
                    for (int k = 0; k < blocks.size(); k++) {
                        if (blocks.get(k).start.opCode == OpCode.LABEL &&
                                ((IRLabelOperand) blocks.get(k).start.operands[0]).getName().equals(((IRLabelOperand) function.instructions.get(j).operands[0]).getName())) {
                            blocks.get(i).children.add(blocks.get(k));
                            blocks.get(k).parents.add(blocks.get(i));
                        }
                    }
                } else if (i + 1 < blocks.size()) {
                    System.out.println(i + " is boring");
                    blocks.get(i).children.add(blocks.get(i + 1));
                    blocks.get(i + 1).parents.add(blocks.get(i));
                }
            }

            for (IRBlock block : blocks) {
                int i = block.start.irLineNumber - function.instructions.get(0).irLineNumber;
                while (i < function.instructions.size() && function.instructions.get(i).irLineNumber <= block.end.irLineNumber) {
                    block.instructions.add(function.instructions.get(i));
                    function.instructions.get(i).block = block;
                    i++;
                }
            }

            //Populate Gen and Kill
            for (IRBlock block : blocks) {
                for (IRInstruction inst : block.instructions) {
                    if (inst.outUsed) {
                        //Populate Gen
                        block.gen.add(inst);
                        //Populate Kill
                        for (IRBlock other_block : blocks) {
                            if (other_block != block) {
                                for (IRInstruction other_inst : other_block.instructions) {
                                    if (other_inst.outUsed && other_inst.out.toString().equals(inst.out.toString())) {
                                        block.kill.add(other_inst);
                                    }
                                }
                            }
                        }
                    }
                }
            }

            //Pre-populate Out
            for (IRBlock block : blocks) {
                block.out.addAll(block.gen);
            }

            boolean changed = true;
            Set<IRInstruction> temp;
            //Populate In and Out
            while (changed) {
                changed = false;
                for (IRBlock block : blocks) {
                    //Populate in
                    if (!block.parents.isEmpty()) {
                        temp = new HashSet<IRInstruction>();
                        for (IRBlock parent : block.parents) {
                            temp.addAll(parent.out);
                        }
                        if (!temp.equals(block.in)) {
                            changed = true;
                            block.in = temp;
                        }
                    }
                    //Populate out
                    block.out = new HashSet<IRInstruction>();
                    block.out.addAll(block.in);
                    block.out.removeAll(block.kill);
                    block.out.addAll(block.gen);
                }
            }

            for (IRBlock block : blocks) {
                System.out.print("Block #" + block.id + "\n  In:" );
                for (IRInstruction inst : block.in) {
                    System.out.println("    " + inst);
                }
                System.out.println("  Out:");
                for (IRInstruction inst : block.out) {
                    System.out.println("    " + inst);
                }
                System.out.println("  Gen:");
                for (IRInstruction inst : block.gen) {
                    System.out.println("    " + inst);
                }
                System.out.println("  Kill:");
                for (IRInstruction inst : block.kill) {
                    System.out.println("    " + inst);
                }
            }

            //Dead Code Elimination, mark
            for (IRInstruction instruction : function.instructions) {
                instruction.mark = false;
                if (isCrit(instruction)) {
                    worklist.add(instruction);
                    instruction.mark = true;
                }
            }
            int idx;
            IRInstruction loc_inst;
            System.out.println("Worklist len: " + worklist.size());
            while (!worklist.isEmpty()) {
                System.out.println("Worklist not empty");
                curr = worklist.remove(0);
                System.out.println("Working on " + curr.irLineNumber + " " + curr.opCode);
                if (curr.inUsed) {
                    for (IROperand op : curr.in) {
                        if (op instanceof IRConstantOperand) {
                            continue;
                        }
                        System.out.println("Reaching definitions for " + curr.irLineNumber + " operator " + op.toString() + ":");
                        boolean done = false;
                        //boolean debug = curr.irLineNumber == 48;
                        //Check locally
                        idx = curr.irLineNumber - 1 - curr.block.start.irLineNumber;
                        while (idx >= 0 && !done) {
                            loc_inst = curr.block.instructions.get(idx);/* 
                            if (debug) {
                                System.out.println(loc_inst + " Out used: " + loc_inst.outUsed + " Out: " + loc_inst.out.toString());
                            } */
                            if (loc_inst.outUsed && loc_inst.out.toString().equals(op.toString())) {
                                done = true;
                                System.out.print(loc_inst.irLineNumber + " ");
                                if (!loc_inst.mark) {
                                    loc_inst.mark = true;
                                    worklist.add(loc_inst);
                                }
                            }
                            idx--;
                        }
                        //Check in
                        if (!done) {
                            for (IRInstruction in_inst: curr.block.in) {
                                if (in_inst.outUsed && in_inst.out.toString().equals(op.toString()) && !in_inst.mark) {
                                    System.out.print(in_inst.irLineNumber + " ");
                                    in_inst.mark = true;
                                    worklist.add(in_inst);
                                }
                            }
                        }
                        System.out.println();
                    }
                }
            }

            //Remove sweep
            List<IRInstruction> remove_list = new ArrayList<IRInstruction>();
            for (IRInstruction inst : function.instructions) {
                if (!inst.mark) {
                    remove_list.add(inst);
                }
            }

            for (IRInstruction inst : remove_list) {
                System.out.println("Removing " + inst.irLineNumber + " " + inst.opCode);
                inst.block.instructions.remove(inst);
                function.instructions.remove(inst);
            }

            for (IRBlock block : blocks) {
                System.out.println("Block " + block.id);
                System.out.println("Ops");
                for (IRInstruction inst : block.instructions) {
                    System.out.println(inst.irLineNumber + " " + inst.opCode);
                }
                System.out.println("Children:");
                for (IRBlock child : block.children) {
                    System.out.print(child.id + " ");
                }
                System.out.println("\n");
            }
            System.out.println("\n\n\n\n\n\n\n\n");
        }

        filePrinter.printProgram(program);
    }

    private static boolean isLeader(IRFunction function, int n) {
        if (n == 0) {
            return true;
        }
        IRInstruction inst = function.instructions.get(n);
        if (Arrays.asList(OpCode.BREQ, OpCode.BRNEQ, OpCode.BRLT, OpCode.BRGT, OpCode.BRLEQ, OpCode.BRGEQ).contains(function.instructions.get(n - 1).opCode)) {
            return true;
        }
        if (inst.opCode != OpCode.LABEL) {
            return false;
        }
        for (IRInstruction curr : function.instructions) {
            if (Arrays.asList(OpCode.GOTO, OpCode.BREQ, OpCode.BRNEQ, OpCode.BRLT, OpCode.BRGT, OpCode.BRLEQ, OpCode.BRGEQ).contains(curr.opCode)) {
                if (((IRLabelOperand) curr.operands[0]).getName().equals(((IRLabelOperand) inst.operands[0]).getName())) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean isCrit(IRInstruction inst) {
        if (critOpCodes.contains(inst.opCode)) {
            return true;
        }
        if (inst.opCode == OpCode.ASSIGN && inst.operands.length == 3) {
            return true;
        }
        return false;
    }
}
