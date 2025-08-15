//package com.nchl.javaparser.service;
//
//import org.springframework.asm.ClassVisitor;
//import org.springframework.asm.FieldVisitor;
//import org.springframework.asm.MethodVisitor;
//import org.springframework.asm.Opcodes;
//
//import java.util.HashMap;
//import java.util.Map;
//
//public class ClassMetricsVisitor extends ClassVisitor {
//
//    private final Map<String, Object> metrics = new HashMap<>();
//    private int methodCount = 0;
//    private int fieldCount = 0;
//    private String className;
//
//    public ClassMetricsVisitor() {
//        super(Opcodes.ASM9);
//    }
//
//    @Override
//    public void visit(int version, int access, String name, String signature,
//                      String superName, String[] interfaces) {
//        this.className = name.replace('/', '.');
//        metrics.put("className", this.className);
//        metrics.put("javaVersion", version);
//    }
//
//    @Override
//    public FieldVisitor visitField(int access, String name, String descriptor, String signature, Object value) {
//        fieldCount++;
//        return super.visitField(access, name, descriptor, signature, value);
//    }
//
//    @Override
//    public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
//        methodCount++;
//        return super.visitMethod(access, name, descriptor, signature, exceptions);
//    }
//
//    @Override
//    public void visitEnd() {
//        metrics.put("methodCount", methodCount);
//        metrics.put("fieldCount", fieldCount);
//    }
//
//    public Map<String, Object> getMetrics() {
//        return metrics;
//    }
//}
