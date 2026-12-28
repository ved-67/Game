using System;
using UnityEngine;
using UnityEngine.EventSystems;
using UnityEngine.UI;
public class TrainingHUD : MonoBehaviour
{
    public event Action OnSwitchRequested;
    private TrainingPlayerController player;
    private TrainingJoystick joystick;
    private Text playerLabel;
    private bool sprintHeld;
    public void SetPlayer(TrainingPlayerController selected,int index)
    {
        player=selected; if(playerLabel!=null)playerLabel.text="PLAYER "+(index+1).ToString("00");
    }
    private void Update()
    {
        if(player==null)return;
        player.SetMoveInput(joystick!=null?joystick.Direction:Vector2.zero);
        player.SetSprinting(sprintHeld);
    }
    private void Start(){BuildUI();}
    private void BuildUI()
    {
        if(FindObjectOfType<EventSystem>()==null)new GameObject("EventSystem",typeof(EventSystem),typeof(StandaloneInputModule));
        GameObject co=new GameObject("Training HUD",typeof(Canvas),typeof(CanvasScaler),typeof(GraphicRaycaster));
        Canvas canvas=co.GetComponent<Canvas>(); canvas.renderMode=RenderMode.ScreenSpaceOverlay;
        CanvasScaler scaler=co.GetComponent<CanvasScaler>(); scaler.uiScaleMode=CanvasScaler.ScaleMode.ScaleWithScreenSize;
        scaler.referenceResolution=new Vector2(1920,1080); scaler.matchWidthOrHeight=.5f;
        MakeText(canvas.transform,"FREE TRAINING",new Vector2(.5f,1),new Vector2(0,-25),new Vector2(320,36),18);
        playerLabel=MakeText(canvas.transform,"PLAYER 01",new Vector2(.5f,1),new Vector2(0,-62),new Vector2(320,48),25);
        GameObject b=Panel(canvas.transform,"Virtual Joystick",new Vector2(0,0),new Vector2(175,175),new Vector2(205,205),new Color(.04f,.07f,.12f,.48f));
        GameObject k=Panel(b.transform,"Joystick Handle",new Vector2(.5f,.5f),Vector2.zero,new Vector2(82,82),new Color(.9f,.94f,1,.82f));
        joystick=b.AddComponent<TrainingJoystick>(); joystick.Configure(b.GetComponent<RectTransform>(),k.GetComponent<RectTransform>());
        ActionButton(canvas.transform,"PASS",new Vector2(1,0),new Vector2(-350,170),new Vector2(118,118),()=>{if(player!=null)player.Pass();});
        ActionButton(canvas.transform,"SHOOT",new Vector2(1,0),new Vector2(-185,130),new Vector2(145,145),()=>{if(player!=null)player.Shoot();});
        ActionButton(canvas.transform,"SKILL",new Vector2(1,0),new Vector2(-390,40),new Vector2(100,100),()=>{if(player!=null)player.SkillMove();});
        ActionButton(canvas.transform,"SWITCH",new Vector2(1,1),new Vector2(-135,-95),new Vector2(130,72),()=>{if(OnSwitchRequested!=null)OnSwitchRequested.Invoke();});
        Button sprint=ActionButton(canvas.transform,"SPRINT",new Vector2(0,0),new Vector2(390,85),new Vector2(125,82),null);
        EventTrigger trigger=sprint.gameObject.AddComponent<EventTrigger>();
        EventTrigger.Entry down=new EventTrigger.Entry{eventID=EventTriggerType.PointerDown};
        down.callback.AddListener(_=>sprintHeld=true); trigger.triggers.Add(down);
        EventTrigger.Entry up=new EventTrigger.Entry{eventID=EventTriggerType.PointerUp};
        up.callback.AddListener(_=>sprintHeld=false); trigger.triggers.Add(up);
    }
    private Text MakeText(Transform parent,string value,Vector2 anchor,Vector2 pos,Vector2 size,int fontSize)
    {
        GameObject o=new GameObject(value,typeof(RectTransform),typeof(Text)); o.transform.SetParent(parent,false);
        RectTransform r=o.GetComponent<RectTransform>(); r.anchorMin=r.anchorMax=anchor;r.anchoredPosition=pos;r.sizeDelta=size;
        Text t=o.GetComponent<Text>();t.text=value;t.font=Resources.GetBuiltinResource<Font>("Arial.ttf");
        t.fontSize=fontSize;t.alignment=TextAnchor.MiddleCenter;t.color=Color.white;return t;
    }
    private GameObject Panel(Transform parent,string name,Vector2 anchor,Vector2 pos,Vector2 size,Color color)
    {
        GameObject o=new GameObject(name,typeof(RectTransform),typeof(Image));o.transform.SetParent(parent,false);
        RectTransform r=o.GetComponent<RectTransform>();r.anchorMin=r.anchorMax=anchor;r.anchoredPosition=pos;r.sizeDelta=size;
        o.GetComponent<Image>().color=color;return o;
    }
    private Button ActionButton(Transform parent,string label,Vector2 anchor,Vector2 pos,Vector2 size,UnityEngine.Events.UnityAction action)
    {
        GameObject o=Panel(parent,label,anchor,pos,size,new Color(.05f,.1f,.19f,.78f));
        Button b=o.AddComponent<Button>();Text t=MakeText(o.transform,label,new Vector2(.5f,.5f),Vector2.zero,size,20);
        t.fontStyle=FontStyle.Bold;if(action!=null)b.onClick.AddListener(action);return b;
    }
}