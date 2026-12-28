using System.Collections.Generic;
using UnityEngine;

public class TrainingGroundBootstrap : MonoBehaviour
{
    [SerializeField] private float pitchLength = 105f;
    [SerializeField] private float pitchWidth = 68f;

    private readonly List<TrainingPlayerController> players = new List<TrainingPlayerController>();
    private int selectedPlayer;

    private void Start()
    {
        BuildPitch();
        BuildGoals();
        TrainingBall ball = BuildBall();
        BuildSquads(ball);
        BuildCamera();
    }

    private void Update()
    {
#if UNITY_EDITOR || UNITY_STANDALONE
        if (Input.GetKeyDown(KeyCode.Tab)) SelectNextPlayer();
#endif
    }

    private void BuildPitch()
    {
        GameObject grass = GameObject.CreatePrimitive(PrimitiveType.Plane);
        grass.name = "Training Pitch";
        grass.transform.localScale = new Vector3(pitchWidth / 10f, 1f, pitchLength / 10f);
        grass.GetComponent<Renderer>().material = MakeMaterial(new Color(0.12f, 0.34f, 0.16f));

        CreateLine(new Vector3(0f, 0.025f, 0f), new Vector3(pitchWidth, 0.025f, 0.12f));
        CreateLine(new Vector3(0f, 0.025f, -pitchLength / 2f + 16.5f), new Vector3(pitchWidth, 0.025f, 0.12f));
        CreateLine(new Vector3(0f, 0.025f, pitchLength / 2f - 16.5f), new Vector3(pitchWidth, 0.025f, 0.12f));

        GameObject centre = GameObject.CreatePrimitive(PrimitiveType.Cylinder);
        centre.name = "Centre Circle Marker";
        centre.transform.position = new Vector3(pitchWidth / 2f, 0.03f, 0f);
        centre.transform.localScale = new Vector3(18.3f, 0.015f, 18.3f);
        centre.GetComponent<Renderer>().material = MakeMaterial(new Color(0.82f, 0.9f, 0.82f));
    }

    private void CreateLine(Vector3 position, Vector3 scale)
    {
        GameObject line = GameObject.CreatePrimitive(PrimitiveType.Cube);
        line.transform.position = position + new Vector3(pitchWidth / 2f, 0f, 0f);
        line.transform.localScale = scale;
        line.GetComponent<Renderer>().material = MakeMaterial(Color.white);
    }

    private void BuildGoals()
    {
        BuildGoal(-pitchLength / 2f + 1f);
        BuildGoal(pitchLength / 2f - 1f);
    }

    private void BuildGoal(float z)
    {
        float x = pitchWidth / 2f;
        float y = 2.44f;
        float half = 3.66f;
        Material white = MakeMaterial(Color.white);
        CreatePost(new Vector3(x - half, y / 2f, z), new Vector3(0.16f, y, 0.16f), white);
        CreatePost(new Vector3(x + half, y / 2f, z), new Vector3(0.16f, y, 0.16f), white);
        CreatePost(new Vector3(x, y, z), new Vector3(7.45f, 0.16f, 0.16f), white);
    }

    private void CreatePost(Vector3 position, Vector3 scale, Material material)
    {
        GameObject post = GameObject.CreatePrimitive(PrimitiveType.Cube);
        post.transform.position = position;
        post.transform.localScale = scale;
        post.GetComponent<Renderer>().material = material;
    }

    private TrainingBall BuildBall()
    {
        GameObject obj = GameObject.CreatePrimitive(PrimitiveType.Sphere);
        obj.name = "Football";
        obj.transform.position = new Vector3(pitchWidth / 2f, 0.22f, 0f);
        obj.transform.localScale = Vector3.one * 0.44f;
        obj.GetComponent<Renderer>().material = MakeMaterial(Color.white);
        Rigidbody body = obj.AddComponent<Rigidbody>();
        body.mass = 0.43f;
        body.drag = 0.08f;
        body.angularDrag = 0.08f;
        TrainingBall trainingBall = obj.AddComponent<TrainingBall>();
        return trainingBall;
    }

    private void BuildSquads(TrainingBall ball)
    {
        Vector3[] formation =
        {
            new Vector3(34f, 0f, -44f), new Vector3(34f, 0f, -28f),
            new Vector3(20f, 0f, -18f), new Vector3(34f, 0f, -16f),
            new Vector3(48f, 0f, -18f), new Vector3(16f, 0f, 0f),
            new Vector3(28f, 0f, -2f), new Vector3(40f, 0f, -2f),
            new Vector3(52f, 0f, 0f), new Vector3(26f, 0f, 18f),
            new Vector3(42f, 0f, 18f)
        };

        for (int team = 0; team < 2; team++)
        {
            for (int i = 0; i < formation.Length; i++)
            {
                Vector3 p = formation[i];
                if (team == 1) p.z = -p.z;
                CreatePlayer(p, team == 0 ? new Color(0.12f, 0.32f, 0.9f) : new Color(0.85f, 0.16f, 0.12f), ball);
            }
        }

        if (players.Count > 0) players[0].gameObject.name = "Selected Player";
    }

    private void CreatePlayer(Vector3 position, Color shirtColor, TrainingBall ball)
    {
        GameObject player = GameObject.CreatePrimitive(PrimitiveType.Capsule);
        player.name = "Training Player";
        player.transform.position = position + Vector3.up;
        player.transform.localScale = new Vector3(0.65f, 1f, 0.65f);
        player.GetComponent<Renderer>().material = MakeMaterial(shirtColor);
        Destroy(player.GetComponent<Collider>());

        CharacterController character = player.AddComponent<CharacterController>();
        character.height = 2f;
        character.radius = 0.38f;
        TrainingPlayerController controller = player.AddComponent<TrainingPlayerController>();
        controller.Initialize(ball);
        players.Add(controller);
    }

    private void SelectNextPlayer()
    {
        if (players.Count == 0) return;
        selectedPlayer = (selectedPlayer + 1) % players.Count;
        TrainingPlayerController player = players[selectedPlayer];
        Camera.main.transform.position = player.transform.position + new Vector3(0f, 7f, -10f);
        Camera.main.transform.LookAt(player.transform.position + Vector3.up);
    }

    private void BuildCamera()
    {
        GameObject cameraObject = new GameObject("Training Camera");
        Camera camera = cameraObject.AddComponent<Camera>();
        camera.tag = "MainCamera";
        cameraObject.transform.position = new Vector3(pitchWidth / 2f, 10f, -13f);
        cameraObject.transform.LookAt(new Vector3(pitchWidth / 2f, 0f, 0f));
        camera.fieldOfView = 58f;

        GameObject lightObject = new GameObject("Training Sun");
        Light sun = lightObject.AddComponent<Light>();
        sun.type = LightType.Directional;
        sun.intensity = 1.1f;
        lightObject.transform.rotation = Quaternion.Euler(48f, -28f, 0f);
    }

    private Material MakeMaterial(Color color)
    {
        Shader shader = Shader.Find("Universal Render Pipeline/Lit");
        if (shader == null) shader = Shader.Find("Standard");
        Material material = new Material(shader);
        material.color = color;
        return material;
    }
}
