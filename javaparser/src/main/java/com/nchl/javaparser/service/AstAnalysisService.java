package com.nchl.javaparser.service;

import com.github.javaparser.StaticJavaParser;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.body.ClassOrInterfaceDeclaration;
import org.json.JSONArray;
import org.json.JSONObject;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class AstAnalysisService {

    public CompilationUnit parseJavaFile(Path filePath) throws IOException {
        return StaticJavaParser.parse(filePath);
    }

    public List<String> getAllClassNames(CompilationUnit cu) {
        return cu.findAll(com.github.javaparser.ast.body.ClassOrInterfaceDeclaration.class)
                .stream()
                .map(c -> c.getName().asString())
                .collect(Collectors.toList());
    }

    public String getAstAsJson(CompilationUnit cu) {
        try {
            JSONObject json = new JSONObject();
            JSONArray classes = new JSONArray();

            cu.findAll(ClassOrInterfaceDeclaration.class).forEach(cls -> {
                JSONObject classJson = new JSONObject();
                classJson.put("name", cls.getNameAsString());

                JSONArray methods = new JSONArray();
                cls.getMethods().forEach(method -> {
                    JSONObject methodJson = new JSONObject();
                    methodJson.put("name", method.getNameAsString());
                    methodJson.put("returnType", method.getType().asString());

                    JSONArray params = new JSONArray();
                    method.getParameters().forEach(p ->
                            params.put(p.getNameAsString() + ": " + p.getType().asString())
                    );
                    methodJson.put("parameters", params);

                    methods.put(methodJson);
                });

                classJson.put("methods", methods);
                classes.put(classJson);
            });

            json.put("classes", classes);
            return json.toString(2); // 2-space indentation
        } catch (Exception e) {
            return "{\"error\":\"AST generation failed\"}";
        }
    }
}