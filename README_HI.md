# Hindi Godot Auto Coder — MVP 0.1

यह Android Studio source project है, Godot Editor addon नहीं है।

## अभी क्या करता है
- Android Storage Access Framework से Godot project folder चुनता है।
- उपयोगकर्ता `.gd` file चुनता है।
- हिंदी prompt Gemini API को भेजकर GDScript बनवाता है।
- कोड preview में दिखाता है।
- केवल स्पष्ट मंजूरी के बाद सेव करने की कोशिश करता है।
- मौजूदा non-empty file को overwrite करने से सुरक्षा रोकती है।

## सीमाएँ / ईमानदार स्थिति
- यह source project है; इस पैकेज में APK नहीं है।
- Android Studio/Gradle से build और असली फोन पर परीक्षण बाकी है।
- Scene/Node में script attach करना शामिल नहीं है।
- SAF provider के कारण folder tree और file URI की write permission डिवाइस के File Manager पर निर्भर कर सकती है।
- API key ऐप में अस्थायी रूप से दर्ज करनी होती है; इसे साझा न करें। Production संस्करण में सुरक्षित backend चाहिए।
- Gemini model/API availability और billing/limits खाते के अनुसार बदल सकते हैं।

## Build
Android Studio में यह folder खोलें, Gradle sync करें, फिर Build APK करें।
Minimum SDK 26, compile SDK 35.

## GitHub से APK build
इस project को GitHub repository में upload करने पर `Actions` workflow APK बना सकता है। Workflow का नाम `Build Android APK` है। Build सफल होने पर Actions run के Artifacts में APK मिलेगा।
