g='app/build.gradle.kts'; s=open(g).read()
if 'commons-compress' not in s:
    s=s.replace('implementation(files("libs/sherpa-onnx-1.12.20.aar"))',
      'implementation(files("libs/sherpa-onnx-1.12.20.aar"))\n    implementation("org.apache.commons:commons-compress:1.26.2")')
s=s.replace('versionCode = 61','versionCode = 62')
open(g,'w').write(s)

p='app/src/main/java/com/devil/ruqaiya/ui/SettingsScreen.kt'; s=open(p).read()
if 'OfflineVoiceExtractor' not in s:
    s=s.replace('import com.devil.ruqaiya.voice.VoiceModelDownloader',
      'import com.devil.ruqaiya.voice.VoiceModelDownloader\nimport com.devil.ruqaiya.voice.OfflineVoiceExtractor')
    anchor='''colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF8B5CF6))
                        ) { Text(if (downloading) "Download hocche..." else "Model Download Koro", color = Color.White) }'''
    btn=anchor+'''
                Button(
                    enabled = !downloading,
                    onClick = {
                        downloading = true
                        scope.launch {
                            val msg = withContext(Dispatchers.IO) {
                                OfflineVoiceExtractor.extractAll(context) { m ->
                                    scope.launch(Dispatchers.Main) { voiceStatus = m }
                                }
                            }
                            voiceStatus = msg
                            downloading = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF059669))
                ) { Text("Model Extract + Test", color = Color.White) }'''
    assert anchor in s, "anchor paini"
    s=s.replace(anchor, btn, 1)
open(p,'w').write(s)
print("OK boss Step 2 ready")
