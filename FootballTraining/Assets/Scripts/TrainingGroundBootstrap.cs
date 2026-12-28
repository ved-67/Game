using System.Collections.Generic;
using UnityEngine;
public class TrainingGroundBootstrap : MonoBehaviour
{
    [SerializeField] private float pitchLength = 105f, pitchWidth = 68f;
    private readonly List<TrainingPlayerController> homePlayers = new List<TrainingPlayerController>();
    private TrainingCameraFollow followCamera;
    private TrainingHUD hud;
    private int selectedPlayer;
    private void Start()
    {
        Application.targetFrameRate = 60; Screen.sleepTimeout = SleepTimeout.NeverSleep;
        BuildPitch(); BuildGoals(); TrainingBall ball = BuildBall(); BuildSquads(ball); BuildCamera(); BuildHud(); SelectPlayer(0);
    }
    private void Update()
    {
#if UNITY_EDITOR || UNITY_STANDALONE
        if (Input.GetKeyDown(KeyCode.Tab) && homePlayers.Count > 0) SwitchPlayer();
#endif
    }
    private void BuildPitch()
    {
        GameObject grass = GameObject.CreatePrimitive(PrimitiveType.Plane);
        grass.name = "Full Size Training Pitch";
        grass.transform.localScale = new Vector3(pitchWidth / 10f, 1f, pitchLength / 10f);
        grass.GetComponent<Renderer>().material = MakeMaterial(new Color(0.12f, 0.34f, 0.16f));
        Material white = MakeMaterial(new Color(0.92f, 0.96f, 0.9f));
        Mark(new Vector3(pitchWidth/2f,.025f,0),new Vector3(pitchWidth,.045f,.12f),white);
        Mark(new Vector3(0,.025f,0),new Vector3(.12f,.045f,pitchLength),white);
        Mark(new Vector3(pitchWidth/2f,.025f,-pitchLength/2f),new Vector3(pitchWidth,.045f,.12f),white);
        Mark(new Vector3(pitchWidth/2f,.025f,pitchLength/2f),new Vector3(pitchWidth,.045f,.12f),white);
        Mark(new Vector3(pitchWidth/2f,.026f,-pitchLength/2f+16.5f),new Vector3(40.3f,.045f,.12f),white);
        Mark(new Vector3(pitchWidth/2f,.026f,pitchLength/2f-16.5f),new Vector3(40.3f,.045f,.12f),white);
        GameObject circle=GameObject.CreatePrimitive(PrimitiveType.Cylinder);
        circle.name="Centre Circle Mark"; circle.transform.position=new Vector3(pitchWidth/2f,.027f,0);
        circle.transform.localScale=new Vector3(18.3f,.008f,18.3f); circle.GetComponent<Renderer>().material=white;
    }
    private void Mark(Vector3 p,Vector3 s,Material m)
    {
        GameObject o=GameObject.CreatePrimitive(PrimitiveType.Cube); o.name="Pitch Marking";
        o.transform.position=p; o.transform.localScale=s; o.GetComponent<Renderer>().material=m;
    }
    private void BuildGoals(){ BuildGoal(-pitchLength/2f+.8f); BuildGoal(pitchLength/2f-.8f); }
    private void BuildGoal(float z)
    {
        float x=pitchWidth/2f,h=2.44f,w=3.66f; Material m=MakeMaterial(Color.white);
        Post(new Vector3(x-w,h/2,z),new Vector3(.16f,h,.16f),m);
        Post(new Vector3(x+w,h/2,z),new Vector3(.16f,h,.16f),m);
        Post(new Vector3(x,h,z),new Vector3(7.45f,.16f,.16f),m);
        float back=z<0?2f:-2f;
        Post(new Vector3(x-w,1.2f,z+back),new Vector3(.08f,2.4f,.08f),m);
        Post(new Vector3(x+w,1.2f,z+back),new Vector3(.08f,2.4f,.08f),m);
    }
    private void Post(Vector3 p,Vector3 s,Material m)
    {
        GameObject o=GameObject.CreatePrimitive(PrimitiveType.Cube); o.name="Goal Frame";
        o.transform.position=p; o.transform.localScale=s; o.GetComponent<Renderer>().material=m;
    }
    private TrainingBall BuildBall()
    {
        GameObject o=GameObject.CreatePrimitive(PrimitiveType.Sphere); o.name="Football";
        o.transform.position=new Vector3(pitchWidth/2f,.22f,0); o.transform.localScale=Vector3.one*.44f;
        o.GetComponent<Renderer>().material=MakeMaterial(Color.white); o.AddComponent<Rigidbody>();
        return o.AddComponent<TrainingBall>();
    }
    private void BuildSquads(TrainingBall ball)
    {
        Vector3[] f={
            new Vector3(34,0,-48),new Vector3(34,0,-32),new Vector3(14,0,-21),
            new Vector3(27,0,-24),new Vector3(41,0,-24),new Vector3(54,0,-21),
            new Vector3(17,0,-3),new Vector3(34,0,-7),new Vector3(51,0,-3),
            new Vector3(25,0,17),new Vector3(43,0,17)};
        for(int team=0;team<2;team++) for(int i=0;i<f.Length;i++)
        {
            Vector3 p=f[i]; if(team==1)p.z=-p.z;
            Color c=team==0?new Color(.12f,.32f,.9f):new Color(.85f,.16f,.12f);
            TrainingPlayerController pc=CreatePlayer(p,c,ball);
            if(team==0)homePlayers.Add(pc);
        }
    }
    private TrainingPlayerController CreatePlayer(Vector3 p,Color c,TrainingBall ball)
    {
        GameObject o=GameObject.CreatePrimitive(PrimitiveType.Capsule); o.name="Training Player";
        o.transform.position=p+Vector3.up; o.transform.localScale=new Vector3(.65f,1,.65f);
        o.GetComponent<Renderer>().material=MakeMaterial(c); Destroy(o.GetComponent<Collider>());
        CharacterController cc=o.AddComponent<CharacterController>(); cc.height=2f; cc.radius=.38f;
        TrainingPlayerController pc=o.AddComponent<TrainingPlayerController>(); pc.Initialize(ball); return pc;
    }
    private void BuildCamera()
    {
        GameObject o=new GameObject("Training Camera"); Camera c=o.AddComponent<Camera>();
        c.tag="MainCamera"; c.fieldOfView=58f; followCamera=o.AddComponent<TrainingCameraFollow>();
        GameObject sunObject=new GameObject("Training Sun"); Light sun=sunObject.AddComponent<Light>();
        sun.type=LightType.Directional; sun.intensity=1.15f; sunObject.transform.rotation=Quaternion.Euler(48,-28,0);
    }
    private void BuildHud()
    {
        GameObject o=new GameObject("Training HUD Controller"); hud=o.AddComponent<TrainingHUD>();
        hud.OnSwitchRequested+=SwitchPlayer;
    }
    private void SwitchPlayer(){ if(homePlayers.Count>0)SelectPlayer((selectedPlayer+1)%homePlayers.Count); }
    private void SelectPlayer(int index)
    {
        if(homePlayers.Count==0)return; selectedPlayer=Mathf.Clamp(index,0,homePlayers.Count-1);
        for(int i=0;i<homePlayers.Count;i++)homePlayers[i].SetControlled(i==selectedPlayer);
        TrainingPlayerController p=homePlayers[selectedPlayer];
        if(followCamera!=null)followCamera.SetTarget(p.transform);
        if(hud!=null)hud.SetPlayer(p,selectedPlayer);
    }
    private Material MakeMaterial(Color c)
    {
        Shader s=Shader.Find("Universal Render Pipeline/Lit"); if(s==null)s=Shader.Find("Standard");
        Material m=new Material(s); m.color=c; return m;
    }
}