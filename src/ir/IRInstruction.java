package ir;

import ir.operand.IROperand;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class IRInstruction {

    private static List<OpCode> xyzList = Arrays.asList(OpCode.ADD, OpCode.SUB, OpCode.MULT, OpCode.DIV, OpCode.AND, OpCode.OR);
    private static List<OpCode> yzList = Arrays.asList(OpCode.BREQ, OpCode.BRNEQ, OpCode.BRLT, OpCode.BRGT, OpCode.BRLEQ, OpCode.BRGEQ);
    // Unique cases, RETURN, ASSIGN (+ Array assignment), Function calls, Array store/load

    public enum OpCode {
        ASSIGN,
        ADD, SUB, MULT, DIV, AND, OR,
        GOTO,
        BREQ, BRNEQ, BRLT, BRGT, BRLEQ, BRGEQ,
        RETURN,
        CALL, CALLR,
        ARRAY_STORE, ARRAY_LOAD,
        LABEL;

        @Override
        public String toString() {
            return name().toLowerCase();
        }
    }

    public OpCode opCode;

    public IROperand[] operands;

    public int irLineNumber;

    public boolean mark;

    public IROperand out;

    public boolean outUsed;

    public List<IROperand> in;

    public boolean inUsed;

    public IRBlock block;

    public IRInstruction() {}

    public IRInstruction(OpCode opCode, IROperand[] operands, int irLineNumber) {
        this.opCode = opCode;
        this.operands = operands;
        this.irLineNumber = irLineNumber;
        this.mark = true;
    }
    
    public void populateInOut() {
        if (xyzList.contains(opCode)) {
                this.inUsed = true;
                this.outUsed = true;
                this.out = operands[0];
                this.in = Arrays.asList(operands[1], operands[2]);
        } else if (yzList.contains(opCode)) {
                this.outUsed = false;
                this.inUsed = true;
                this.in = Arrays.asList(operands[1], operands[2]);
        } else if (opCode == OpCode.ASSIGN) {
            if (operands.length == 2) {
                this.inUsed = true;
                this.outUsed = true;
                this.out = operands[0];
                this.in = Arrays.asList(operands[1]);
            } else {
                this.inUsed = true;
                this.outUsed = false;
                this.in = Arrays.asList(operands[1], operands[2]);
            }
        } else if (opCode == OpCode.CALL) {
            this.inUsed = false;
            this.outUsed = false;
            this.in = new ArrayList<IROperand>();
            for (int i = 1; i < operands.length; i++) {
                this.in.add(operands[i]);
                this.inUsed = true;
            }
        } else if (opCode == OpCode.CALLR) {
            this.inUsed = false;
            this.outUsed = true;
            this.out = operands[0];
            this.in = new ArrayList<IROperand>();
            for (int i = 2; i < operands.length; i++) {
                this.in.add(operands[i]);
                this.inUsed = true;
            }
        } else if (opCode == OpCode.ARRAY_LOAD) {
            this.outUsed = true;
            this.inUsed = true;
            this.out = operands[0];
            this.in = Arrays.asList(operands[2]);
        } else if (opCode == OpCode.ARRAY_STORE) {
            this.outUsed = false;
            this.inUsed = true;
            this.in = Arrays.asList(operands[0], operands[2]);
        } else if (opCode == OpCode.RETURN) {
            this.outUsed = false;
            this.inUsed = true;
            this.in = Arrays.asList(operands[0]);
        } else {
            this.inUsed = false;
            this.outUsed = false;
        }
    }

    public String toString() {
        return this.irLineNumber + " " + this.opCode;
    }
}
