using UnityEngine;
using UnityEngine.EventSystems;
using UnityEngine.UI;

public class TrainingHUD : MonoBehaviour
{
    private TrainingPlayerController player;
    private TrainingJoystick joystick;
    private Text playerLabel;
    private Button passButton, shootButton, skillButton, switchButton;
    private bool sprintHeld;

    public void SetPlayer(TrainingPlayerController selected, int index)
    {
        player = selected;
        if (playerLabel != null) playerLabel.text = "PLAYER " + (index + 1).ToString("00");
    }

    private void Start()
    {
        BuildUI();
    }

    private void Update()
    {
        if (player != null)
        {
            player.SetMoveInput(joystick != null ? joystick.Direction : Vector2.zero);
            player.SetSprinting(sprintHeld);
        }
    }

    private void BuildUI()
    {
        if (FindObjectOfType<EventSystem>() == null)
        {
            GameObject es = new GameObject("EventSystem", typeof(EventSystem), typeof(StandaloneInputModule));
        }

        GameObject canvasObject = new GameObject("Training HUD", typeof(Canvas), typeof(CanvasScaler), typeof(GraphicRaycaster));
        Canvas canvas = canvasObject.GetComponent<Canvas>();
        canvas.renderMode = RenderMode.ScreenSpaceOverlay;
        CanvasScaler scaler = canvasObject.GetComponent<CanvasScaler>();
        scaler.uiScaleMode = CanvasScaler.ScaleMode.ScaleWithScreenSize;
        scaler.referenceResolution = new Vector2(1920f, 1080f);
        scaler.matchWidthOrHeight = 0.5f;

        playerLabel = MakeText(canvas.transform, "PLAYER 01", new Vector2(0.5f, 1f), new Vector2(0f, -58f), new Vector2(300f, 54f), 25);
        MakeText(canvas.transform, "FREE TRAINING", new Vector2(0.5f, 1f), new Vector2(0f, -20f), new Vector2(300f, 35f), 16);

        GameObject joystickBase = MakePanel(canvas.transform, "Joystick", new Vector2(0f, 0f), new Vector2(165f, 160f), new Vector2(190f, 190f), new Color(0.05f, 0.08f, 0.12f, 0.38f));
        RectTransform baseRect = joystickBase.GetComponent<RectTransform>();
        GameObject knob = MakePanel(joystickBase.transform, "Handle", new Vector2(0.5f, 0.5f), Vector2.zero, new Vector2(78f, 78f), new Color(0.85f, 0.9f, 1f, 0.72f));
        TrainingJoystick joy = joystickBase.AddComponent<TrainingJoystick>();
        joy.Configure(baseRect, knob.GetComponent<RectTransform>());
        joystick = joy;

        MakeActionButton(canvas.transform, "PASS", new Vector2(1f, 0f), new Vector2(-355f, 175f), new Vector2(118f, 118f), () => { if (player != null) player.Pass(); });
        MakeActionButton(canvas.transform, "SHOOT", new Vector2(1f, 0f), new Vector2(-185f, 130f), new Vector2(145f, 145f), () => { if (player != null) player.Shoot(); });
        MakeActionButton(canvas.transform, "SKILL", new Vector2(1f, 0f), new Vector2(-390f, 45f), new Vector2(100f, 100f), () => { if (player != null) player.SkillMove(); });
        MakeActionButton(canvas.transform, "SWITCH", new Vector2(1f, 1f), new Vector2(-130f, -105f), new Vector2(125f, 70f), () => SendMessage("SwitchRequested", SendMessageOptions.DontRequireReceiver));

        Button sprint = MakeActionButton(canvas.transform, "SPRINT", new Vector2(0f, 0f), new Vector2(390f, 85f), new Vector2(120f, 80f), null);
        EventTrigger trigger = sprint.gameObject.AddComponent<EventTrigger>();
        EventTrigger.Entry down = new EventTrigger.Entry { eventID = EventTriggerType.PointerDown };
        down.callback.AddListener(_ => sprintHeld = true);
        trigger.triggers.Add(down);
        EventTrigger.Entry up = new EventTrigger.Entry { eventID = EventTriggerType.PointerUp };
        up.callback.AddListener(_ => sprintHeld = false);
        trigger.triggers.Add(up);
    }

    private Text MakeText(Transform parent, string value, Vector2 anchor, Vector2 position, Vector2 size, int fontSize)
    {
        GameObject obj = new GameObject(value, typeof(RectTransform), typeof(Text));
        obj.transform.SetParent(parent, false);
        RectTransform rect = obj.GetComponent<RectTransform>();
        rect.anchorMin = rect.anchorMax = anchor;
        rect.anchoredPosition = position;
        rect.sizeDelta = size;
        Text text = obj.GetComponent<Text>();
        text.text = value;
        text.font = Resources.GetBuiltinResource<Font>("Arial.ttf");
        text.fontSize = fontSize;
        text.alignment = TextAnchor.MiddleCenter;
        text.color = Color.white;
        return text;
    }

    private GameObject MakePanel(Transform parent, string name, Vector2 anchor, Vector2 position, Vector2 size, Color color)
    {
        GameObject obj = new GameObject(name, typeof(RectTransform), typeof(Image));
        obj.transform.SetParent(parent, false);
        RectTransform rect = obj.GetComponent<RectTransform>();
        rect.anchorMin = rect.anchorMax = anchor;
        rect.anchoredPosition = position;
        rect.sizeDelta = size;
        obj.GetComponent<Image>().color = color;
        return obj;
    }

    private Button MakeActionButton(Transform parent, string label, Vector2 anchor, Vector2 position, Vector2 size, UnityEngine.Events.UnityAction action)
    {
        GameObject obj = MakePanel(parent, label, anchor, position, size, new Color(0.08f, 0.12f, 0.2f, 0.72f));
        Button button = obj.AddComponent<Button>();
        Text text = MakeText(obj.transform, label, new Vector2(0.5f, 0.5f), Vector2.zero, size, 20);
        text.fontStyle = FontStyle.Bold;
        if (action != null) button.onClick.AddListener(action);
        return button;
    }
}
