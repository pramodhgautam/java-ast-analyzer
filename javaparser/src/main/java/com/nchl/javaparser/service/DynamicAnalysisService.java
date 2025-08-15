package com.nchl.javaparser.service;

import com.github.javaparser.StaticJavaParser;
import com.github.javaparser.ast.CompilationUnit;
import org.objectweb.asm.*;
import org.springframework.stereotype.Service;

import javax.tools.*;
import java.io.*;
import java.lang.reflect.Method;
import java.net.URI;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class DynamicAnalysisService {
    private final JavaCompiler compiler;
    private final AstAnalysisService astService;

    public DynamicAnalysisService(AstAnalysisService astService) {
        this.astService = astService;
        this.compiler = ToolProvider.getSystemJavaCompiler();

        if (this.compiler == null) {
            throw new IllegalStateException("""
                JDK compiler not available. Ensure:
                1. You're using JDK (not JRE)
                2. JAVA_HOME points to JDK (currently: %s)
                3. JDK version is 17+
                """.formatted(System.getProperty("java.home")));
        }
    }

//    private JavaCompiler getCompiler() {
//        // First try standard approach
//        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
//        if (compiler != null) {
//            return compiler;
//        }
//
//        // Fallback for modular JDK
//        try {
//            Class<?> javacToolClass = Class.forName("com.sun.tools.javac.api.JavacTool");
//            Method createMethod = javacToolClass.getMethod("create");
//            return (JavaCompiler) createMethod.invoke(null);
//        } catch (Exception e) {
//            throw new IllegalStateException("""
//                Failed to get Java compiler. Ensure:
//                1. Using JDK (not JRE) - current JAVA_HOME: %s
//                2. JDK version is 17+ - current version: %s
//                """.formatted(
//                    System.getProperty("java.home"),
//                    System.getProperty("java.version")
//            ), e);
//        }
//    }

//    private StandardJavaFileManager createFileManager(JavaCompiler compiler) {
//        try {
//            // Standard approach for modern JDKs
//            return compiler.getStandardFileManager(
//                    null,  // diagnostic listener
//                    null,  // locale
//                    StandardCharsets.UTF_8
//            );
//        } catch (Exception e) {
//            throw new IllegalStateException("Failed to create file manager", e);
//        }
//    }


    public Map<String, Object> analyze(Path sourcePath) throws Exception {
        // 1. Static Analysis
        CompilationUnit cu = astService.parseJavaFile(sourcePath);
        Map<String, Object> staticResults = Map.of(
                "classNames", astService.getAllClassNames(cu),
                "ast", astService.getAstAsJson(cu)
        );

        // 2. Dynamic Analysis
        Map<String, Object> dynamicResults = performDynamicAnalysis(sourcePath);

        return Map.of(
                "staticAnalysis", staticResults,
                "dynamicAnalysis", dynamicResults,
                "timestamp", Instant.now()
        );
    }

    private Map<String, Object> performDynamicAnalysis(Path sourcePath) {
        Map<String, Object> results = new HashMap<>();
        try {
            // Read the file content first
            String fileContent = Files.readString(sourcePath);

            // Extract the class name properly
            String className = extractClassName(fileContent);
            if (className == null) {
                results.put("error", "Could not determine class name from source");
                return results;
            }

            // Create temp directory to avoid filename conflicts
            Path tempDir = Files.createTempDirectory("java-compile-");

            // Create properly named temp file
            Path tempFile = tempDir.resolve(className + ".java");
            Files.write(tempFile, fileContent.getBytes(StandardCharsets.UTF_8));

            // Compile using modern approach
            Process compileProcess = new ProcessBuilder()
                    .command("javac", tempFile.toString())
                    .directory(tempDir.toFile())
                    .start();

            int exitCode = compileProcess.waitFor();
            if (exitCode != 0) {
                results.put("error", "Compilation failed: " +
                        new String(compileProcess.getErrorStream().readAllBytes()));
                return results;
            }

            // Execute using reflection
            URLClassLoader classLoader = new URLClassLoader(
                    new URL[] { tempDir.toUri().toURL() }
            );
            Class<?> cls = classLoader.loadClass(className);

            // Execute main method
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            PrintStream originalOut = System.out;
            System.setOut(new PrintStream(out));

            try {
                Method main = cls.getMethod("main", String[].class);
                main.invoke(null, (Object) new String[]{});
            } catch (NoSuchMethodException ignored) {
                // main method is optional
            }

            System.setOut(originalOut);
            results.put("mainOutput", out.toString());

            // Execute greet method if it exists
            try {
                Object instance = cls.getDeclaredConstructor().newInstance();
                Method greet = cls.getMethod("greet", String.class);
                results.put("greetOutput", greet.invoke(instance, "Dynamic Test"));
            } catch (NoSuchMethodException ignored) {
                // greet method is optional
            }

            // Clean up
            Files.deleteIfExists(tempDir.resolve(className + ".class"));
            Files.deleteIfExists(tempFile);
            Files.deleteIfExists(tempDir);

        } catch (Exception e) {
            results.put("error", e.toString());
        }
        return results;
    }

    private String extractClassName(String fileContent) {
        // More robust class name extraction
        Pattern pattern = Pattern.compile("public\\s+class\\s+(\\w+)");
        Matcher matcher = pattern.matcher(fileContent);
        if (matcher.find()) {
            return matcher.group(1);
        }

        // Fallback for non-public classes
        pattern = Pattern.compile("class\\s+(\\w+)");
        matcher = pattern.matcher(fileContent);
        return matcher.find() ? matcher.group(1) : null;
    }

//    private Map<String, Object> compileAndExecute(Path sourceFile, String className) {
//        Map<String, Object> results = new HashMap<>();
//
//        try {
//            // 1. Compile to memory
//            Map<String, byte[]> compiledClasses = compileToMemory(sourceFile);
//            if (compiledClasses == null || compiledClasses.isEmpty()) {
//                results.put("error", "Compilation failed - check your Java syntax");
//                return results;
//            }
//
//            // 2. Get class bytes
//            final byte[] classBytes = compiledClasses.get(className.replace('.', '/') + ".class");
//            if (classBytes == null) {
//                results.put("error", "Class bytes not found");
//                return results;
//            }
//
//            // 3. Create final copy of className
//            final String finalClassName = className;
//
//            // 4. Execute with timeout
//            ExecutorService executor = Executors.newSingleThreadExecutor();
//            Future<Map<String, Object>> future = executor.submit(new Callable<Map<String, Object>>() {
//                @Override
//                public Map<String, Object> call() throws Exception {
//                    return executeMethods(finalClassName, classBytes);
//                }
//            });
//
//            try {
//                results = future.get(5, TimeUnit.SECONDS);
//            } catch (TimeoutException e) {
//                future.cancel(true);
//                results.put("error", "Execution timed out");
//            } finally {
//                executor.shutdownNow();
//            }
//
//        } catch (Exception e) {
//            results.put("error", e.getMessage());
//        }
//        return results;
//    }
//
//    private Map<String, byte[]> compileToMemory(Path sourceFile) throws IOException {
//        try (MemoryFileManager fileManager = new MemoryFileManager((StandardJavaFileManager) compiler)) {
//            // Create properly named JavaFileObject
//            JavaFileObject source = new SimpleJavaFileObject(
//                    sourceFile.toUri(),
//                    JavaFileObject.Kind.SOURCE
//            ) {
//                @Override
//                public CharSequence getCharContent(boolean ignoreEncodingErrors) {
//                    try {
//                        return Files.readString(sourceFile);
//                    } catch (IOException e) {
//                        throw new RuntimeException(e);
//                    }
//                }
//            };
//
//            JavaCompiler.CompilationTask task = compiler.getTask(
//                    null,
//                    fileManager,
//                    null,
//                    List.of("-g"), // Generate debug info
//                    null,
//                    List.of(source)
//            );
//
//            if (!task.call()) {
//                return Collections.emptyMap();
//            }
//            return fileManager.getClassBytes();
//        }
//    }

//    private Map<String, Object> executeMethods(String className, byte[] classBytes) throws Exception {
//        Map<String, Object> results = new HashMap<>();
//        Map<String, byte[]> classMap = Map.of(
//                className.replace('.', '/') + ".class", classBytes
//        );
//
//        MemoryClassLoader loader = new MemoryClassLoader(classMap);
//        Class<?> loadedClass = loader.loadClass(className);
//
//        // Execute main method
//        try {
//            ByteArrayOutputStream out = new ByteArrayOutputStream();
//            PrintStream originalOut = System.out;
//            System.setOut(new PrintStream(out));
//
//            Method main = loadedClass.getMethod("main", String[].class);
//            main.invoke(null, (Object) new String[]{});
//
//            System.setOut(originalOut);
//            results.put("mainOutput", out.toString());
//        } catch (NoSuchMethodException ignored) {}
//
//        // Execute other methods
//        try {
//            Object instance = loadedClass.getDeclaredConstructor().newInstance();
//            Method greet = loadedClass.getMethod("greet", String.class);
//            results.put("greetOutput", greet.invoke(instance, "Dynamic Test"));
//        } catch (Exception e) {
//            results.put("greetError", e.getMessage());
//        }
//
//        // Add metrics
//        results.put("metrics", calculateMetrics(classBytes));
//        return results;
//    }

//    private Map<String, Object> calculateMetrics(byte[] bytecode) {
//        ClassReader reader = new ClassReader(bytecode);
//        ClassMetricsVisitor visitor = new ClassMetricsVisitor();
//        reader.accept(visitor, ClassReader.SKIP_DEBUG);
//        return visitor.getMetrics();
//    }

    // Updated MemoryFileManager
//    static class MemoryFileManager extends ForwardingJavaFileManager<StandardJavaFileManager> {
//        private final Map<String, byte[]> classBytes = new HashMap<>();
//
//        MemoryFileManager(StandardJavaFileManager fileManager) {
//            super(fileManager);
//        }
//
//        @Override
//        public JavaFileObject getJavaFileForOutput(Location location,
//                                                   String className,
//                                                   JavaFileObject.Kind kind,
//                                                   FileObject sibling) throws IOException {
//            if (kind == JavaFileObject.Kind.CLASS) {
//                return new MemoryOutputFileObject(className, this);
//            }
//            return super.getJavaFileForOutput(location, className, kind, sibling);
//        }
//
//        void addClassFile(String className, byte[] bytes) {
//            classBytes.put(className, bytes);
//        }
//
//        Map<String, byte[]> getClassBytes() {
//            return new HashMap<>(classBytes);
//        }
//
//        static class MemoryOutputFileObject extends SimpleJavaFileObject {
//            private final ByteArrayOutputStream bos = new ByteArrayOutputStream();
//            private final MemoryFileManager manager;
//
//            MemoryOutputFileObject(String className, MemoryFileManager manager) {
//                super(URI.create("bytecode:///" + className + ".class"), Kind.CLASS);
//                this.manager = manager;
//            }
//
//            @Override
//            public OutputStream openOutputStream() {
//                bos.reset();
//                return new FilterOutputStream(bos) {
//                    @Override
//                    public void close() throws IOException {
//                        super.close();
//                        manager.addClassFile(
//                                URI.create("bytecode:///" + getName()).getPath().substring(1),
//                                bos.toByteArray()
//                        );
//                    }
//                };
//            }
//        }
//    }

//    private static class JavaSourceFromPath extends SimpleJavaFileObject {
//        private final Path path;
//
//        JavaSourceFromPath(Path path) {
//            super(path.toUri(), Kind.SOURCE);
//            this.path = path;
//        }
//
//        @Override
//        public CharSequence getCharContent(boolean ignoreEncodingErrors) throws IOException {
//            return Files.readString(path);
//        }
//    }

//    private static class MemoryClassLoader extends ClassLoader {
//        private final Map<String, byte[]> classBytes;
//
//        MemoryClassLoader(Map<String, byte[]> classBytes) {
//            this.classBytes = classBytes;
//        }
//
//        @Override
//        protected Class<?> findClass(String name) throws ClassNotFoundException {
//            String path = name.replace('.', '/') + ".class";
//            byte[] bytes = classBytes.get(path);
//            if (bytes == null) {
//                throw new ClassNotFoundException(name);
//            }
//            return defineClass(name, bytes, 0, bytes.length);
//        }
//    }
//
//    private static class ClassMetricsVisitor extends ClassVisitor {
//        private int methodCount = 0;
//        private int complexity = 0;
//
//        ClassMetricsVisitor() {
//            super(Opcodes.ASM9);
//        }
//
//        @Override
//        public MethodVisitor visitMethod(int access, String name, String descriptor,
//                                       String signature, String[] exceptions) {
//            methodCount++;
//            return new MethodVisitor(Opcodes.ASM9) {
//                @Override
//                public void visitJumpInsn(int opcode, Label label) {
//                    complexity++;
//                    super.visitJumpInsn(opcode, label);
//                }
//            };
//        }
//
//        Map<String, Object> getMetrics() {
//            return Map.of(
//                "methodCount", methodCount,
//                "cyclomaticComplexity", complexity,
//                "instructionCount", complexity * 3 // Estimation
//            );
//        }
//    }
}