// Copyright (C) 2026 Amalgam Solucoes em TI Ltda.
// SPDX-License-Identifier: Apache-2.0
import groovy.json.JsonSlurper

def modelFile = new File(basedir, 'target/totalcross/project-model.json')
if (!modelFile.isFile()) {
    throw new IllegalStateException("Preview project model was not created: ${modelFile}")
}

def model = new JsonSlurper().parse(modelFile)
assert model.buildTool == 'MAVEN' : "Unexpected build tool: ${model.buildTool}"
assert model.mainClass == 'demo.App' : "Unexpected main class: ${model.mainClass}"
assert model.sdkVersion == '7.3.0' : "Unexpected SDK version: ${model.sdkVersion}"
assert model.sdkCoordinate == 'com.totalcross:totalcross-sdk:7.3.0' : "Unexpected SDK coordinate: ${model.sdkCoordinate}"
assert model.preview.buildTool == 'MAVEN' : "Unexpected preview build tool: ${model.preview.buildTool}"
assert model.preview.sdkVersion == '7.3.0' : "Unexpected preview SDK version: ${model.preview.sdkVersion}"
assert new File(basedir, 'target/totalcross/preview-session.json').isFile()
return true
assert new File(model.project).canonicalFile == basedir.canonicalFile
assert model.dependencies.count { new File(it).name == 'totalcross-sdk-7.3.0.jar' } == 1
