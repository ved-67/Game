#if UNITY_EDITOR
using UnityEditor;
using UnityEditor.SceneManagement;
using UnityEngine;
using UnityEngine.SceneManagement;

public static class TrainingSceneBuilder
{
    [MenuItem("Football Training/Create Free Training Scene")]
    public static void CreateScene()
    {
        if (!AssetDatabase.IsValidFolder("Assets/Scenes"))
            AssetDatabase.CreateFolder("Assets", "Scenes");

        Scene scene = EditorSceneManager.NewScene(NewSceneSetup.EmptyScene, NewSceneMode.Single);
        GameObject bootstrap = new GameObject("TrainingGroundBootstrap");
        bootstrap.AddComponent<TrainingGroundBootstrap>();
        PlayerSettings.companyName = "Vedant Games";
        PlayerSettings.productName = "Football Training";
        PlayerSettings.SetApplicationIdentifier(BuildTargetGroup.Android, "com.vedant.footballtraining");
        PlayerSettings.defaultInterfaceOrientation = UIOrientation.LandscapeLeft;
        PlayerSettings.Android.targetArchitectures = AndroidArchitecture.ARM64;
        EditorSceneManager.MarkSceneDirty(scene);
        EditorSceneManager.SaveScene(scene, "Assets/Scenes/Training.unity");
        EditorBuildSettings.scenes = new[]
        {
            new EditorBuildSettingsScene("Assets/Scenes/Training.unity", true)
        };
        Debug.Log("Free Training scene created. Switch to Android in Build Profiles and build an APK.");
    }
}
#endif
