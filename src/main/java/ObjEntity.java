public class ObjEntity extends Entity {

    public int id;
    public int count;

    public ObjEntity() {
    }

    @Override
    public Model getModel() {
        ObjType type = ObjType.get(id);
        return type.getModel(count);
    }

}
