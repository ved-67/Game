using UnityEngine;
using UnityEngine.EventSystems;
using UnityEngine.UI;

public class TrainingJoystick : MonoBehaviour, IPointerDownHandler, IPointerUpHandler, IDragHandler
{
    [SerializeField] private RectTransform background;
    [SerializeField] private RectTransform handle;
    public Vector2 Direction { get; private set; }

    public void Configure(RectTransform baseRect, RectTransform knob)
    {
        background = baseRect;
        handle = knob;
    }

    public void OnPointerDown(PointerEventData eventData) { OnDrag(eventData); }

    public void OnDrag(PointerEventData eventData)
    {
        if (background == null || handle == null) return;
        if (!RectTransformUtility.ScreenPointToLocalPointInRectangle(background, eventData.position, eventData.pressEventCamera, out Vector2 point)) return;
        float radius = background.sizeDelta.x * 0.38f;
        Vector2 clamped = Vector2.ClampMagnitude(point, radius);
        handle.anchoredPosition = clamped;
        Direction = clamped / Mathf.Max(1f, radius);
    }

    public void OnPointerUp(PointerEventData eventData)
    {
        Direction = Vector2.zero;
        if (handle != null) handle.anchoredPosition = Vector2.zero;
    }
}
