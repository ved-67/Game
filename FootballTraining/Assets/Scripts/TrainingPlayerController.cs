using UnityEngine;

[RequireComponent(typeof(CharacterController))]
public class TrainingPlayerController : MonoBehaviour
{
    [SerializeField] private float walkSpeed = 4.2f;
    [SerializeField] private float sprintSpeed = 6.2f;
    [SerializeField] private float turnSpeed = 720f;
    [SerializeField] private float kickRange = 2.5f;

    private CharacterController controller;
    private TrainingBall ball;
    private Vector2 moveInput;
    private bool sprinting;
    private bool isControlled;

    public bool IsControlled => isControlled;

    public void Initialize(TrainingBall trainingBall) { ball = trainingBall; }

    private void Awake() { controller = GetComponent<CharacterController>(); }

    public void SetControlled(bool value)
    {
        isControlled = value;
        moveInput = Vector2.zero;
        sprinting = false;
    }

    public void SetMoveInput(Vector2 input) { if (isControlled) moveInput = Vector2.ClampMagnitude(input, 1f); }
    public void SetSprinting(bool value) { if (isControlled) sprinting = value; }

    private void Update()
    {
        if (!isControlled) return;
        Vector3 move = new Vector3(moveInput.x, 0f, moveInput.y);
#if UNITY_EDITOR || UNITY_STANDALONE
        if (moveInput.sqrMagnitude < 0.01f)
            move = new Vector3(Input.GetAxisRaw("Horizontal"), 0f, Input.GetAxisRaw("Vertical"));
        sprinting = sprinting || Input.GetKey(KeyCode.LeftShift);
        if (Input.GetKeyDown(KeyCode.Space)) Shoot();
        if (Input.GetKeyDown(KeyCode.E)) Pass();
#endif
        if (move.sqrMagnitude > 1f) move.Normalize();
        if (move.sqrMagnitude > 0.001f)
        {
            Quaternion target = Quaternion.LookRotation(move, Vector3.up);
            transform.rotation = Quaternion.RotateTowards(transform.rotation, target, turnSpeed * Time.deltaTime);
        }
        controller.SimpleMove(move * (sprinting ? sprintSpeed : walkSpeed));
        sprinting = false;
    }

    public void Pass()
    {
        if (!CanReachBall()) return;
        Vector3 direction = transform.forward;
        ball.Kick(direction, 7.5f);
    }

    public void Shoot()
    {
        if (!CanReachBall()) return;
        ball.Kick(transform.forward + Vector3.up * 0.08f, 11.5f);
    }

    public void SkillMove()
    {
        if (!CanReachBall()) return;
        ball.Kick(transform.forward + transform.right * 0.35f, 4.2f);
    }

    private bool CanReachBall()
    {
        return ball != null && Vector3.Distance(transform.position, ball.transform.position) <= kickRange;
    }
}
