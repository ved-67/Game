using UnityEngine;

[RequireComponent(typeof(Rigidbody), typeof(SphereCollider))]
public class TrainingBall : MonoBehaviour
{
    [SerializeField] private float maxKickImpulse = 14f;
    private Rigidbody body;

    private void Awake()
    {
        body = GetComponent<Rigidbody>();
        body.mass = 0.43f;
        body.drag = 0.12f;
        body.angularDrag = 0.08f;
        body.collisionDetectionMode = CollisionDetectionMode.ContinuousDynamic;
        body.interpolation = RigidbodyInterpolation.Interpolate;
        SphereCollider sphere = GetComponent<SphereCollider>();
        sphere.radius = 0.5f;
        sphere.material = new PhysicMaterial("Football") { bounciness = 0.42f, dynamicFriction = 0.45f, staticFriction = 0.5f };
    }

    public void Kick(Vector3 direction, float power)
    {
        if (body == null) body = GetComponent<Rigidbody>();
        Vector3 impulse = direction.normalized * Mathf.Clamp(power, 0f, maxKickImpulse);
        body.AddForce(impulse, ForceMode.Impulse);
        body.AddTorque(Vector3.Cross(Vector3.up, direction.normalized) * power * 0.22f, ForceMode.Impulse);
    }
}
