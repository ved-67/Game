using UnityEngine;

[RequireComponent(typeof(Rigidbody), typeof(SphereCollider))]
public class TrainingBall : MonoBehaviour
{
    [SerializeField] private float maxKickImpulse = 12f;
    private Rigidbody body;

    private void Awake()
    {
        body = GetComponent<Rigidbody>();
        body.mass = 0.43f;
        body.drag = 0.08f;
        body.angularDrag = 0.08f;
        body.collisionDetectionMode = CollisionDetectionMode.ContinuousDynamic;
        body.interpolation = RigidbodyInterpolation.Interpolate;
    }

    public void Kick(Vector3 direction, float power)
    {
        if (body == null) body = GetComponent<Rigidbody>();
        Vector3 flat = new Vector3(direction.x, 0.12f, direction.z).normalized;
        body.AddForce(flat * Mathf.Clamp(power, 0f, maxKickImpulse), ForceMode.Impulse);
    }
}
