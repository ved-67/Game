using UnityEngine;

public class TrainingCameraFollow : MonoBehaviour
{
    private Transform target;
    private Vector3 offset = new Vector3(0f, 8.5f, -11f);
    private float smooth = 7f;

    public void SetTarget(Transform newTarget) { target = newTarget; }

    private void LateUpdate()
    {
        if (target == null) return;
        Vector3 wanted = target.position + target.TransformDirection(offset);
        transform.position = Vector3.Lerp(transform.position, wanted, smooth * Time.deltaTime);
        Vector3 lookPoint = target.position + Vector3.up * 1.1f + target.forward * 3f;
        transform.rotation = Quaternion.Slerp(transform.rotation, Quaternion.LookRotation(lookPoint - transform.position), smooth * Time.deltaTime);
    }
}
